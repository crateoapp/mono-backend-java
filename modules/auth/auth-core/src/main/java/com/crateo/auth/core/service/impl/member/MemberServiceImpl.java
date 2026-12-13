package com.crateo.auth.core.service.impl.member;

import static com.crateo.auth.core.constant.member.MemberConstants.DETAIL_CANNOT_DEACTIVATE_SELF;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.component.AuthVersionStore;
import com.crateo.auth.core.component.RoleSetValidator;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.model.member.MemberChange;
import com.crateo.auth.core.model.member.MemberRolesChange;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.service.member.MemberRecordService;
import com.crateo.auth.core.service.member.MemberService;
import com.crateo.auth.core.service.member.MembershipService;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import java.util.OptionalLong;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The {@code MemberService} implementation; its behaviour, constraints and method documentation live on the
 * interface. Holds no transaction itself.
 */
@Service
public class MemberServiceImpl implements MemberService {

    private static final Logger log = LoggerFactory.getLogger(MemberServiceImpl.class);

    private final AuthVersionStore authVersionStore;
    private final RoleSetValidator roleSetValidator;
    private final MembershipService membershipService;
    private final MemberRecordService memberRecordService;
    private final SecurityAuditService securityAuditService;

    /**
     * Creates the service.
     *
     * @param authVersionStore     refuses a changed member's access tokens
     * @param roleSetValidator     checks new roles and their locations
     * @param membershipService    drops a member's cached access
     * @param memberRecordService  writes the change
     * @param securityAuditService the security audit log
     */
    public MemberServiceImpl(
            AuthVersionStore authVersionStore,
            RoleSetValidator roleSetValidator,
            MembershipService membershipService,
            MemberRecordService memberRecordService,
            SecurityAuditService securityAuditService
    ) {
        this.authVersionStore = authVersionStore;
        this.roleSetValidator = roleSetValidator;
        this.membershipService = membershipService;
        this.memberRecordService = memberRecordService;
        this.securityAuditService = securityAuditService;
    }

    @Override
    public void changeStatus(MemberChange change) {
        boolean changed = switch (change.status()) {
            case ACTIVE -> reactivate(change);
            case DEACTIVATED -> deactivate(change);
        };
        if (changed) {
            membershipService.evictAccess(change.userId());
        }
    }

    @Override
    public void changeRoles(MemberRolesChange change) {
        roleSetValidator.requireValidShape(change.roles());
        roleSetValidator.requireActiveLocations(change.roles(), change.businessId());
        OptionalLong authVersion = auditRefusals(() -> memberRecordService.changeRoles(change),
                outcome -> audit(outcome, change));
        if (authVersion.isEmpty()) {
            return;
        }
        authVersionStore.raise(change.userId(), authVersion.getAsLong());
        membershipService.evictAccess(change.userId());
        audit(AuditOutcome.SUCCESS, change);
        log.info("User {} changed the roles of member {} of business {} to {}", change.changedBy(), change.userId(),
                change.businessId(), change.roles());
    }

    /**
     * Refuses self-deactivation, deactivates the member and refuses their access tokens.
     *
     * @param change the member, business and caller
     * @return {@code false} when the member was already deactivated
     * @throws CrateoException with {@code AUTH_CANNOT_DEACTIVATE_SELF}, {@code AUTH_LAST_OWNER} or
     *                         {@code COMMON_NOT_FOUND}
     */
    private boolean deactivate(MemberChange change) {
        if (change.userId().equals(change.changedBy())) {
            audit(AuditAction.DEACTIVATE_MEMBER, AuditOutcome.SELF_DEACTIVATION, change);
            throw new CrateoException(AuthErrorCode.CANNOT_DEACTIVATE_SELF, DETAIL_CANNOT_DEACTIVATE_SELF);
        }
        OptionalLong authVersion = auditRefusals(() -> memberRecordService.deactivate(change),
                outcome -> audit(AuditAction.DEACTIVATE_MEMBER, outcome, change));
        if (authVersion.isEmpty()) {
            return false;
        }
        authVersionStore.raise(change.userId(), authVersion.getAsLong());
        audit(AuditAction.DEACTIVATE_MEMBER, AuditOutcome.SUCCESS, change);
        log.info("User {} deactivated member {} of business {}", change.changedBy(), change.userId(),
                change.businessId());
        return true;
    }

    /**
     * Reactivates the member.
     *
     * @param change the member, business and caller
     * @return {@code false} when the member was already active
     * @throws CrateoException with {@code COMMON_NOT_FOUND}
     */
    private boolean reactivate(MemberChange change) {
        boolean reactivated = auditRefusals(() -> memberRecordService.reactivate(change),
                outcome -> audit(AuditAction.REACTIVATE_MEMBER, outcome, change));
        if (!reactivated) {
            return false;
        }
        audit(AuditAction.REACTIVATE_MEMBER, AuditOutcome.SUCCESS, change);
        log.info("User {} reactivated member {} of business {}", change.changedBy(), change.userId(),
                change.businessId());
        return true;
    }

    /**
     * Runs {@code write} and audits its {@code AUTH_LAST_OWNER} or {@code COMMON_NOT_FOUND} refusal before
     * rethrowing it.
     *
     * @param write the member write
     * @param audit writes the audit entry for an outcome
     * @param <T>   the write's result
     * @return the write's result
     */
    private static <T> T auditRefusals(Supplier<T> write, Consumer<AuditOutcome> audit) {
        try {
            return write.get();
        } catch (CrateoException e) {
            if (e.errorCode() == AuthErrorCode.LAST_OWNER) {
                audit.accept(AuditOutcome.LAST_OWNER);
            } else if (e.errorCode() == CommonErrorCode.NOT_FOUND) {
                audit.accept(AuditOutcome.MEMBER_NOT_FOUND);
            }
            throw e;
        }
    }

    /**
     * Writes one {@code action} audit entry for {@code change}'s caller, business and client IP.
     *
     * @param action  what was attempted
     * @param outcome how it ended
     * @param change  the change
     */
    private void audit(AuditAction action, AuditOutcome outcome, MemberChange change) {
        securityAuditService.audit(new AuditEntry(action, outcome, change.changedBy(), change.businessId(),
                change.clientIp()));
    }

    /**
     * Writes one {@code CHANGE_MEMBER_ROLES} audit entry for {@code change}'s caller, business and client IP.
     *
     * @param outcome how it ended
     * @param change  the change
     */
    private void audit(AuditOutcome outcome, MemberRolesChange change) {
        securityAuditService.audit(new AuditEntry(AuditAction.CHANGE_MEMBER_ROLES, outcome, change.changedBy(),
                change.businessId(), change.clientIp()));
    }
}
