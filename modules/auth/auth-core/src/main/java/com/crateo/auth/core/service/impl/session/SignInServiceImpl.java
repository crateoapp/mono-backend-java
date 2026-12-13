package com.crateo.auth.core.service.impl.session;

import static com.crateo.auth.core.constant.session.SignInConstants.DETAIL_INVALID_BUSINESS_SELECTION;
import static com.crateo.auth.core.constant.session.SignInConstants.DETAIL_INVALID_CREDENTIALS;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.model.session.IssuedTokens;
import com.crateo.auth.core.model.session.SessionAccess;
import com.crateo.auth.core.model.session.SignInResult.SelectionRequired;
import com.crateo.auth.core.model.session.SignInResult.SignedIn;
import com.crateo.auth.core.model.session.SignInResult;
import com.crateo.auth.core.model.user.AppUserModel;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.service.member.MembershipService;
import com.crateo.auth.core.service.password.PasswordEncoderService;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.auth.core.service.session.SelectionTokenService;
import com.crateo.auth.core.service.session.SessionService;
import com.crateo.auth.core.service.session.SignInService;
import com.crateo.auth.core.service.signup.VerificationResendService;
import com.crateo.auth.core.util.Emails;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * The {@code SignInService} implementation; its behaviour, constraints and method documentation live on the interface.
 */
@Service
public class SignInServiceImpl implements SignInService {

    private final AppUserRepo appUserRepo;
    private final MembershipService membershipService;
    private final PasswordEncoderService passwordEncoderService;
    private final RateLimitService rateLimitService;
    private final SessionService sessionService;
    private final SelectionTokenService selectionTokenService;
    private final SecurityAuditService securityAuditService;
    private final VerificationResendService verificationResendService;

    /**
     * Creates the service.
     *
     * @param appUserRepo               the user rows
     * @param sessionService            starts sessions
     * @param rateLimitService          limits sign-ins per client IP and per email
     * @param membershipService         reads each user's active businesses and roles
     * @param securityAuditService      the security audit log
     * @param selectionTokenService     issues and checks business-selection tokens
     * @param passwordEncoderService    checks passwords
     * @param verificationResendService sends an unverified user a new verification link
     */
    public SignInServiceImpl(
            AppUserRepo appUserRepo,
            SessionService sessionService,
            RateLimitService rateLimitService,
            MembershipService membershipService,
            SecurityAuditService securityAuditService,
            SelectionTokenService selectionTokenService,
            PasswordEncoderService passwordEncoderService,
            VerificationResendService verificationResendService
    ) {
        this.appUserRepo = appUserRepo;
        this.membershipService = membershipService;
        this.passwordEncoderService = passwordEncoderService;
        this.rateLimitService = rateLimitService;
        this.sessionService = sessionService;
        this.selectionTokenService = selectionTokenService;
        this.securityAuditService = securityAuditService;
        this.verificationResendService = verificationResendService;
    }

    @Override
    public SignInResult signIn(String email, String password, String clientIp) {
        rateLimitService.requireIpAllowed(RateLimitScope.SIGN_IN, clientIp);
        String normalized = Emails.normalize(email);
        return TenantContext.callAsSystem(() -> {
            reserveAttempt(normalized, clientIp);
            AppUserModel user = authenticate(normalized, password, clientIp);
            rateLimitService.clearFailures(normalized);
            if (!user.emailVerified()) {
                audit(AuditAction.SIGN_IN, AuditOutcome.EMAIL_UNVERIFIED, user.id(), null, clientIp);
                return verificationResendService.resendAfterSignIn(user, normalized, clientIp);
            }
            return openSession(user, clientIp);
        });
    }

    @Override
    public IssuedTokens selectBusiness(String selectionToken, TenantId tenantId, String clientIp) {
        rateLimitService.requireIpAllowed(RateLimitScope.SIGN_IN, clientIp);
        UUID userId = selectionTokenService.verify(selectionToken).orElse(null);
        return TenantContext.callAsSystem(() -> startSelected(userId, tenantId, clientIp));
    }

    /**
     * Starts the session of the selection token's user in {@code tenantId}: guard, the token was valid and the user
     * still has an active membership with a role there (otherwise audited as {@code INVALID_SELECTION}); then starts
     * the session and audits the success. Runs in the caller's system scope.
     *
     * @param userId   the selection token's user, or {@code null} when the token was invalid or expired
     * @param tenantId the chosen business
     * @param clientIp the caller's IP address
     * @return the session's tokens
     * @throws CrateoException with {@code AUTH_INVALID_BUSINESS_SELECTION} when {@code userId} is null or the user has
     *                         no active membership in {@code tenantId}
     */
    private IssuedTokens startSelected(@Nullable UUID userId, TenantId tenantId, String clientIp) {
        SessionAccess access = Optional.ofNullable(userId)
                .flatMap(user -> membershipService.sessionAccess(user, tenantId))
                .orElseThrow(() -> invalidSelection(userId, tenantId, clientIp));
        IssuedTokens tokens = sessionService.start(access);
        audit(AuditAction.SELECT_BUSINESS, AuditOutcome.SUCCESS, access.userId(), tenantId.value(), clientIp);
        return tokens;
    }

    /**
     * Takes one of {@code email}'s sign-in attempts before its password is checked, and audits a refusal.
     *
     * @param email    the normalised address
     * @param clientIp the caller's IP address
     * @throws CrateoException with {@code COMMON_RATE_LIMITED} when the email has no attempts left
     */
    private void reserveAttempt(String email, String clientIp) {
        try {
            rateLimitService.reserveAttempt(email);
        } catch (CrateoException locked) {
            audit(AuditAction.SIGN_IN, AuditOutcome.LOCKED_OUT, null, null, clientIp);
            throw locked;
        }
    }

    /**
     * Returns the user with {@code email} when {@code password} is theirs. When no hashing slot frees up in time, the
     * attempt taken for this sign-in is given back, since the password was never checked.
     *
     * @param email    the normalised address
     * @param password the password
     * @param clientIp the caller's IP address
     * @return the user
     * @throws CrateoException with {@code AUTH_INVALID_CREDENTIALS} when the email is unknown or the password wrong,
     *                         or {@code AUTH_SIGN_IN_BUSY} when no hashing slot frees up in time
     */
    private AppUserModel authenticate(String email, String password, String clientIp) {
        try {
            return checkPassword(email, password, clientIp);
        } catch (CrateoException e) {
            if (e.errorCode() == AuthErrorCode.SIGN_IN_BUSY) {
                rateLimitService.refundAttempt(email);
            }
            throw e;
        }
    }

    /**
     * Returns the user with {@code email} when {@code password} is theirs. An unknown email still runs one password
     * check, against a dummy hash, so it takes as long as a wrong password. A failure keeps the attempt taken for this
     * sign-in, so it counts towards the email's lockout, and is audited.
     *
     * @param email    the normalised address
     * @param password the password
     * @param clientIp the caller's IP address
     * @return the user
     * @throws CrateoException with {@code AUTH_INVALID_CREDENTIALS} when the email is unknown or the password wrong,
     *                         or {@code AUTH_SIGN_IN_BUSY} when no hashing slot frees up in time
     */
    private AppUserModel checkPassword(String email, String password, String clientIp) {
        Optional<AppUserModel> found = appUserRepo.findByEmail(email);
        if (found.isEmpty()) {
            passwordEncoderService.matchDummy(password);
            throw failedSignIn(null, clientIp);
        }
        AppUserModel user = found.get();
        if (!passwordEncoderService.matches(password, user.passwordHash())) {
            throw failedSignIn(user.id(), clientIp);
        }
        return user;
    }

    /**
     * Opens the session of an authenticated {@code user}: straight into the only active business, or a selection
     * token when there are several. Audits the outcome.
     *
     * @param user     the authenticated user
     * @param clientIp the caller's IP address
     * @return the sign-in result
     * @throws CrateoException with {@code AUTH_INVALID_CREDENTIALS} when the user has no active business
     */
    private SignInResult openSession(AppUserModel user, String clientIp) {
        Map<UUID, Map<String, Role>> access = membershipService.activeAccess(user.id());
        if (access.isEmpty()) {
            audit(AuditAction.SIGN_IN, AuditOutcome.NO_ACTIVE_MEMBERSHIP, user.id(), null, clientIp);
            throw invalidCredentials();
        }
        if (access.size() > 1) {
            audit(AuditAction.SIGN_IN, AuditOutcome.BUSINESS_SELECTION_REQUIRED, user.id(), null, clientIp);
            return new SelectionRequired(selectionTokenService.issue(user.id()), sorted(access));
        }
        Map.Entry<UUID, Map<String, Role>> only = access.entrySet().iterator().next();
        SessionAccess session = new SessionAccess(user.id(), TenantId.of(only.getKey()), only.getValue(),
                user.authVersion(), user.identity());
        IssuedTokens tokens = sessionService.start(session);
        audit(AuditAction.SIGN_IN, AuditOutcome.SUCCESS, user.id(), only.getKey(), clientIp);
        return new SignedIn(tokens);
    }

    /**
     * Returns the business IDs of {@code access} in ID order, so the client gets a stable list. O(b log b) in the
     * user's businesses.
     *
     * @param access the access per business
     * @return the sorted IDs
     */
    private static List<UUID> sorted(Map<UUID, Map<String, Role>> access) {
        return access.keySet().stream().sorted().toList();
    }

    /**
     * Audits a failed sign-in and returns the error to throw. The attempt taken for it stays taken, so it counts
     * towards the email's lockout.
     *
     * @param userId   the user, when the email is known
     * @param clientIp the caller's IP address
     * @return {@code AUTH_INVALID_CREDENTIALS}
     */
    private CrateoException failedSignIn(@Nullable UUID userId, String clientIp) {
        audit(AuditAction.SIGN_IN, AuditOutcome.INVALID_CREDENTIALS, userId, null, clientIp);
        return invalidCredentials();
    }

    /**
     * Audits a refused business selection and returns the error to throw.
     *
     * @param userId   the user, when the selection token was valid
     * @param tenantId the chosen business
     * @param clientIp the caller's IP address
     * @return {@code AUTH_INVALID_BUSINESS_SELECTION}
     */
    private CrateoException invalidSelection(@Nullable UUID userId, TenantId tenantId, String clientIp) {
        audit(AuditAction.SELECT_BUSINESS, AuditOutcome.INVALID_SELECTION, userId, tenantId.value(), clientIp);
        return new CrateoException(AuthErrorCode.INVALID_BUSINESS_SELECTION, DETAIL_INVALID_BUSINESS_SELECTION);
    }

    /**
     * Writes one async audit entry, in the caller's system scope.
     *
     * @param action     what was attempted
     * @param outcome    how it ended
     * @param userId     the user, when known
     * @param businessId the business, when known
     * @param clientIp   the caller's IP address
     */
    private void audit(AuditAction action, AuditOutcome outcome, @Nullable UUID userId, @Nullable UUID businessId,
                       String clientIp) {
        securityAuditService.audit(new AuditEntry(action, outcome, userId, businessId, clientIp, true));
    }

    /**
     * Returns the error for credentials that do not open a session; the same whatever the reason.
     *
     * @return {@code AUTH_INVALID_CREDENTIALS}
     */
    private static CrateoException invalidCredentials() {
        return new CrateoException(AuthErrorCode.INVALID_CREDENTIALS, DETAIL_INVALID_CREDENTIALS);
    }
}
