package com.crateo.auth.core.service.impl.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.DETAIL_ACCOUNT_FIELD_REQUIRED;
import static com.crateo.auth.core.constant.invite.InviteConstants.DETAIL_ALREADY_MEMBER;
import static com.crateo.auth.core.constant.password.PasswordConstants.FIELD_PASSWORD;
import static com.crateo.platform.contracts.Constants.FIELD_FIRST_NAME;
import static com.crateo.platform.contracts.Constants.FIELD_LAST_NAME;
import static com.crateo.verification.api.VerificationApiConstants.DETAIL_TOKEN_INVALID;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.dto.request.invite.AcceptInviteReq;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.enums.MemberRefusal;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.invite.AccountSetup;
import com.crateo.auth.core.model.invite.InviteAcceptance;
import com.crateo.auth.core.model.invite.InviteInspection;
import com.crateo.auth.core.model.invite.PendingInvite;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.model.user.AppUserModel;
import com.crateo.auth.core.model.user.UserIdentity;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.InvitationRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.service.invite.InviteAcceptService;
import com.crateo.auth.core.service.invite.InviteRecordService;
import com.crateo.auth.core.service.member.MembershipService;
import com.crateo.auth.core.service.password.PasswordEncoderService;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.customer.api.CustomerApi;
import com.crateo.customer.api.dto.query.BusinessQuery;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.verification.api.VerificationApi;
import com.crateo.verification.api.VerificationErrorCode;
import com.crateo.verification.api.dto.command.UseInviteCommand;
import com.crateo.verification.api.dto.query.TokenCheckQuery;
import com.crateo.verification.api.dto.result.CheckChallengeResult;
import com.crateo.verification.api.enums.VerificationPurpose;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * The {@code InviteAcceptService} implementation; its behaviour, constraints and method documentation live on the
 * interface. Reads run in the system scope; the accept transaction runs in the invite's business scope.
 */
@Service
public class InviteAcceptServiceImpl implements InviteAcceptService {

    private static final Logger log = LoggerFactory.getLogger(InviteAcceptServiceImpl.class);

    private final CustomerApi customerApi;
    private final AppUserRepo appUserRepo;
    private final InvitationRepo invitationRepo;
    private final MembershipRepo membershipRepo;
    private final VerificationApi verificationApi;
    private final RateLimitService rateLimitService;
    private final MembershipService membershipService;
    private final InviteRecordService inviteRecordService;
    private final SecurityAuditService securityAuditService;
    private final PasswordEncoderService passwordEncoderService;

    /**
     * Creates the service.
     *
     * @param customerApi            reads the business's name
     * @param appUserRepo            finds the account of the invite's email
     * @param invitationRepo         reads the pending invite
     * @param membershipRepo         finds the email's membership status in the business
     * @param verificationApi        checks and uses the invite token
     * @param rateLimitService       limits requests per client IP
     * @param membershipService      drops the user's cached access after they join
     * @param inviteRecordService    writes the acceptance
     * @param securityAuditService   the security audit log
     * @param passwordEncoderService hashes the password of a new or unverified account
     */
    public InviteAcceptServiceImpl(
            CustomerApi customerApi,
            AppUserRepo appUserRepo,
            InvitationRepo invitationRepo,
            MembershipRepo membershipRepo,
            VerificationApi verificationApi,
            RateLimitService rateLimitService,
            MembershipService membershipService,
            InviteRecordService inviteRecordService,
            SecurityAuditService securityAuditService,
            PasswordEncoderService passwordEncoderService
    ) {
        this.customerApi = customerApi;
        this.appUserRepo = appUserRepo;
        this.invitationRepo = invitationRepo;
        this.membershipRepo = membershipRepo;
        this.verificationApi = verificationApi;
        this.rateLimitService = rateLimitService;
        this.membershipService = membershipService;
        this.inviteRecordService = inviteRecordService;
        this.securityAuditService = securityAuditService;
        this.passwordEncoderService = passwordEncoderService;
    }

    @Override
    public Optional<InviteInspection> inspect(String token, String clientIp) {
        rateLimitService.requireIpAllowed(RateLimitScope.INVITE_ACCEPT, clientIp);
        CheckChallengeResult check = verificationApi.checkToken(new TokenCheckQuery(VerificationPurpose.INVITE, token));
        return Optional.ofNullable(check.subjectId()).flatMap(this::findPending).map(invite -> {
            String businessName = customerApi.getBusiness(new BusinessQuery(invite.businessId())).name();
            boolean accountExists =
                    TenantContext.callAsSystem(() -> appUserRepo.existsVerifiedByEmail(invite.email()));
            return new InviteInspection(Objects.requireNonNull(check.expiresAt()), businessName, invite.email(),
                    accountExists);
        });
    }

    @Override
    public UUID accept(AcceptInviteReq request, String clientIp) {
        rateLimitService.requireIpAllowed(RateLimitScope.INVITE_ACCEPT, clientIp);
        UUID inviteId = useToken(request.token(), clientIp);
        PendingInvite invite = findPending(inviteId).orElseThrow(() -> tokenRefused(clientIp));
        AppUserModel user = findUser(invite.email()).orElse(null);
        if (Objects.nonNull(user)) {
            requireNotMember(invite, user.id(), clientIp);
        }
        AccountSetup accountSetup = Objects.nonNull(user) && user.emailVerified()
                ? null
                : accountSetup(invite, request);
        UUID userId = saveAcceptance(new InviteAcceptance(clientIp, invite, user, accountSetup));
        if (!membershipService.evictAccess(userId)) {
            log.warn("Could not drop the cached access of user {}: business {} may not show until the cache expires",
                    userId, invite.businessId());
        }
        TenantContext.runAsSystem(() -> audit(AuditOutcome.SUCCESS, userId, invite.businessId(), clientIp));
        log.info("User {} accepted invite {} to business {}", userId, invite.inviteId(), invite.businessId());
        return invite.businessId();
    }

    /**
     * Finds invite {@code inviteId}, in the system scope, if it is still pending.
     *
     * @param inviteId the invite the token was issued for
     * @return the pending invite, or empty
     */
    private Optional<PendingInvite> findPending(UUID inviteId) {
        return TenantContext.callAsSystem(() -> invitationRepo.findPending(inviteId, InvitationStatus.PENDING.name()));
    }

    /**
     * Finds the account of {@code email}, in the system scope.
     *
     * @param email the invite's normalised email
     * @return the account, or empty when the email has none
     */
    private Optional<AppUserModel> findUser(String email) {
        return TenantContext.callAsSystem(() -> appUserRepo.findByEmail(email));
    }

    /**
     * Refuses, and audits, the accept when {@code userId} has any membership in the invite's business.
     *
     * @param invite   the pending invite
     * @param userId   the user who owns the invite's email
     * @param clientIp the caller's IP address
     * @throws CrateoException with {@code AUTH_MEMBER_DEACTIVATED} or {@code AUTH_ALREADY_MEMBER}
     */
    private void requireNotMember(PendingInvite invite, UUID userId, String clientIp) {
        TenantContext.callAsSystem(() -> membershipRepo.findStatusByEmail(invite.email(), invite.businessId()))
                .map(MemberRefusal::forStatus)
                .ifPresent(refusal -> {
                    TenantContext.runAsSystem(() -> audit(refusal.outcome(), userId, invite.businessId(), clientIp));
                    throw refusal.exception();
                });
    }

    /**
     * Checks the names and password sent for a new or unverified account, and hashes the password.
     *
     * @param invite  the pending invite
     * @param request the names and password as sent
     * @return the account setup, with the invite's email
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} or {@code AUTH_SIGN_IN_BUSY}
     */
    private AccountSetup accountSetup(PendingInvite invite, AcceptInviteReq request) {
        UserIdentity identity = UserIdentity.trimmed(required(request.firstName(), FIELD_FIRST_NAME),
                required(request.lastName(), FIELD_LAST_NAME), request.otherNames(), invite.email());
        String password = required(request.password(), FIELD_PASSWORD);
        return new AccountSetup(identity, passwordEncoderService.hash(password));
    }

    /**
     * Returns {@code value}, a field a new or unverified account needs.
     *
     * @param value the field as sent, if at all
     * @param field the field's name, for the message
     * @return {@code value}
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code value} is missing or blank
     */
    private static String required(@Nullable String value, String field) {
        if (StringUtils.isBlank(value)) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED,
                    String.format(DETAIL_ACCOUNT_FIELD_REQUIRED, field));
        }
        return value;
    }

    /**
     * Has VerificationModule use {@code token}, and audits a refused token.
     *
     * @param token    the token from the link
     * @param clientIp the caller's IP address
     * @return the invite the token was issued for
     * @throws CrateoException with {@code VERIFICATION_TOKEN_INVALID}
     */
    private UUID useToken(String token, String clientIp) {
        try {
            return verificationApi.useInvite(new UseInviteCommand(token)).inviteId();
        } catch (CrateoException e) {
            if (e.errorCode() == VerificationErrorCode.TOKEN_INVALID) {
                auditTokenRefused(clientIp);
            }
            throw e;
        }
    }

    /**
     * Writes {@code acceptance}, handing a unique-key clash to {@code recordAfterClash}.
     *
     * @param acceptance the checked accept
     * @return the joined user
     * @throws CrateoException with {@code AUTH_INVITE_NOT_PENDING}, or as {@code recordAfterClash} throws
     */
    private UUID saveAcceptance(InviteAcceptance acceptance) {
        try {
            return writeInBusiness(acceptance);
        } catch (DuplicateKeyException e) {
            return recordAfterClash(e, acceptance);
        }
    }

    /**
     * Runs {@code write} in the invite's business scope, auditing {@code AUTH_INVITE_NOT_PENDING}.
     *
     * @param acceptance the checked accept
     * @return the joined user
     * @throws CrateoException        with {@code AUTH_INVITE_NOT_PENDING} when the invite stopped being pending
     * @throws DuplicateKeyException when a unique key clashes
     */
    private UUID writeInBusiness(InviteAcceptance acceptance) {
        try {
            return TenantContext.callAs(TenantId.of(acceptance.invite().businessId()), () -> write(acceptance));
        } catch (CrateoException e) {
            if (e.errorCode() == AuthErrorCode.INVITE_NOT_PENDING) {
                TenantContext.runAsSystem(() -> audit(AuditOutcome.INVITE_NOT_PENDING, null,
                        acceptance.invite().businessId(), acceptance.clientIp()));
            }
            throw e;
        }
    }

    /**
     * Accepts as a new, verified or unverified user, depending on {@code acceptance}'s account.
     *
     * @param acceptance the checked accept
     * @return the joined user
     */
    private UUID write(InviteAcceptance acceptance) {
        if (Objects.isNull(acceptance.user())) {
            return inviteRecordService.acceptAsNewUser(acceptance.invite(),
                    Objects.requireNonNull(acceptance.accountSetup()));
        }
        if (acceptance.user().emailVerified()) {
            return inviteRecordService.acceptAsMember(acceptance.invite(), acceptance.user().id());
        }
        return inviteRecordService.acceptAsUnverifiedUser(acceptance.user().id(), acceptance.invite(),
                Objects.requireNonNull(acceptance.accountSetup()));
    }

    /**
     * Refuses a membership clash as {@code AUTH_ALREADY_MEMBER}, or retries once, without further retries, against the
     * account created meanwhile.
     *
     * @param clash      the clash
     * @param acceptance the accept whose transaction clashed
     * @return the joined user, after the retry
     * @throws CrateoException       with {@code AUTH_ALREADY_MEMBER}, or as the retry throws
     * @throws DuplicateKeyException {@code clash} when no account with the email is found
     */
    private UUID recordAfterClash(DuplicateKeyException clash, InviteAcceptance acceptance) {
        if (Objects.nonNull(acceptance.user())) {
            throw alreadyMember(clash, acceptance.user().id(), acceptance);
        }
        AppUserModel created = findUser(acceptance.invite().email()).orElseThrow(() -> clash);
        log.info("An account with the email of invite {} was created while it was accepted; joining it instead",
                acceptance.invite().inviteId());
        requireNotMember(acceptance.invite(), created.id(), acceptance.clientIp());
        InviteAcceptance retry = acceptance.withUser(created);
        try {
            return writeInBusiness(retry);
        } catch (DuplicateKeyException e) {
            throw alreadyMember(e, created.id(), retry);
        }
    }

    /**
     * Audits {@code AUTH_ALREADY_MEMBER} for a membership clash and builds its error.
     *
     * @param clash      the clash, kept as the cause
     * @param userId     the user who already has the membership
     * @param acceptance the accept that clashed
     * @return the {@code AUTH_ALREADY_MEMBER} error, to throw
     */
    private CrateoException alreadyMember(DuplicateKeyException clash, UUID userId, InviteAcceptance acceptance) {
        TenantContext.runAsSystem(() -> audit(AuditOutcome.ALREADY_MEMBER, userId, acceptance.invite().businessId(),
                acceptance.clientIp()));
        return new CrateoException(AuthErrorCode.ALREADY_MEMBER, DETAIL_ALREADY_MEMBER, clash);
    }

    /**
     * Audits a refused link and builds the same error a refused token gets.
     *
     * @param clientIp the caller's IP address
     * @return the {@code VERIFICATION_TOKEN_INVALID} error, to throw
     */
    private CrateoException tokenRefused(String clientIp) {
        auditTokenRefused(clientIp);
        return new CrateoException(VerificationErrorCode.TOKEN_INVALID, DETAIL_TOKEN_INVALID);
    }

    /**
     * Writes the {@code VERIFICATION_TOKEN_INVALID} audit entry of a refused link, in the system scope.
     *
     * @param clientIp the caller's IP address
     */
    private void auditTokenRefused(String clientIp) {
        TenantContext.runAsSystem(() -> audit(AuditOutcome.VERIFICATION_TOKEN_INVALID, null, null, clientIp));
    }

    /**
     * Writes one {@code ACCEPT_INVITE} audit entry, in the caller's system scope.
     *
     * @param outcome    how it ended
     * @param userId     the user, when known
     * @param businessId the invite's business, when known
     * @param clientIp   the caller's IP address
     */
    private void audit(AuditOutcome outcome, @Nullable UUID userId, @Nullable UUID businessId, String clientIp) {
        securityAuditService.audit(new AuditEntry(AuditAction.ACCEPT_INVITE, outcome, userId, businessId, clientIp));
    }
}
