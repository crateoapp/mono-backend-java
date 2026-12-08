package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.constant.PasswordConstants.FIELD_PASSWORD;
import static com.crateo.auth.core.constant.SignInConstants.DETAIL_INVALID_BUSINESS_SELECTION;
import static com.crateo.auth.core.constant.SignInConstants.DETAIL_INVALID_CREDENTIALS;
import static com.crateo.auth.core.constant.SignInConstants.FIELD_AUDIT;
import static com.crateo.auth.core.constant.SignInConstants.FIELD_HASHER;
import static com.crateo.auth.core.constant.SignInConstants.FIELD_MEMBERSHIPS;
import static com.crateo.auth.core.constant.SignInConstants.FIELD_RATE_LIMITER;
import static com.crateo.auth.core.constant.SignInConstants.FIELD_SELECTION_TOKEN;
import static com.crateo.auth.core.constant.SignInConstants.FIELD_SELECTION_TOKENS;
import static com.crateo.auth.core.constant.SignInConstants.FIELD_SESSIONS;
import static com.crateo.auth.core.constant.SignInConstants.FIELD_USERS;
import static com.crateo.auth.core.constant.TokenConstants.FIELD_CLIENT_IP;
import static com.crateo.auth.core.constant.UserConstants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.AuditEntry;
import com.crateo.auth.core.model.IssuedTokens;
import com.crateo.auth.core.model.SessionAccess;
import com.crateo.auth.core.model.SignInResult.SelectionRequired;
import com.crateo.auth.core.model.SignInResult.SignedIn;
import com.crateo.auth.core.model.SignInResult;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.service.MembershipService;
import com.crateo.auth.core.service.PasswordService;
import com.crateo.auth.core.service.RateLimitService;
import com.crateo.auth.core.service.SecurityAuditService;
import com.crateo.auth.core.service.SelectionTokenService;
import com.crateo.auth.core.service.SessionService;
import com.crateo.auth.core.service.SignInService;
import com.crateo.auth.core.util.Emails;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.core.tenant.TenantContext;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Signs users in by email and password (design doc §8, PRD protections 1 and 2). A user with one active business is
 * signed in to it; a user with several gets a five-minute selection token and picks one with
 * {@code selectBusiness}. Every outcome is written to the security audit log.
 *
 * <p>No response tells whether an account exists: an unknown email, a wrong password and a user with no active
 * business all get {@code AUTH_INVALID_CREDENTIALS}, and an unknown email still runs one Argon2id check so it takes as
 * long as a wrong password. Sign-ins are limited per client IP, and an email is locked for a while after repeated
 * failures, whether or not it has an account.
 *
 * <p>The work runs in {@code TenantContext.callAsSystem}: these requests carry no access token, and every query filters
 * by user explicitly. No transaction is open while a password is hashed.
 *
 * <p>The constraints, {@code @Validated} and the method documentation live on {@code SignInService}. The {@code Guards}
 * checks remain for direct calls that bypass the proxy.
 */
@Service
public class SignInServiceImpl implements SignInService {

    private final AppUserRepo users;
    private final MembershipService memberships;
    private final PasswordService hasher;
    private final RateLimitService rateLimiter;
    private final SessionService sessions;
    private final SelectionTokenService selectionTokens;
    private final SecurityAuditService audit;

    /**
     * Creates the service.
     *
     * @param users           the user rows
     * @param memberships     reads each user's active businesses and roles
     * @param hasher          checks passwords
     * @param rateLimiter     limits sign-ins per client IP and per email
     * @param sessions        starts sessions
     * @param selectionTokens issues and checks business-selection tokens
     * @param audit           the security audit log
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public SignInServiceImpl(@NotNull AppUserRepo users, @NotNull MembershipService memberships,
                             @NotNull PasswordService hasher, @NotNull RateLimitService rateLimiter,
                             @NotNull SessionService sessions, @NotNull SelectionTokenService selectionTokens,
                             @NotNull SecurityAuditService audit) {
        Guards.requireNonNull(users, FIELD_USERS);
        Guards.requireNonNull(memberships, FIELD_MEMBERSHIPS);
        Guards.requireNonNull(hasher, FIELD_HASHER);
        Guards.requireNonNull(rateLimiter, FIELD_RATE_LIMITER);
        Guards.requireNonNull(sessions, FIELD_SESSIONS);
        Guards.requireNonNull(selectionTokens, FIELD_SELECTION_TOKENS);
        Guards.requireNonNull(audit, FIELD_AUDIT);
        this.users = users;
        this.memberships = memberships;
        this.hasher = hasher;
        this.rateLimiter = rateLimiter;
        this.sessions = sessions;
        this.selectionTokens = selectionTokens;
        this.audit = audit;
    }

    @Override
    public SignInResult signIn(String email, String password, String clientIp) {
        Guards.requireNotBlank(email, FIELD_EMAIL);
        Guards.requireNotBlank(password, FIELD_PASSWORD);
        Guards.requireNotBlank(clientIp, FIELD_CLIENT_IP);
        rateLimiter.requireIpAllowed(RateLimitScope.SIGN_IN, clientIp);
        String normalized = Emails.normalize(email);
        return TenantContext.callAsSystem(() -> {
            reserveAttempt(normalized, clientIp);
            AppUser user = authenticate(normalized, password, clientIp);
            rateLimiter.clearFailures(normalized);
            return openSession(user, clientIp);
        });
    }

    @Override
    public IssuedTokens selectBusiness(String selectionToken, UUID businessId, String clientIp) {
        Guards.requireNotBlank(selectionToken, FIELD_SELECTION_TOKEN);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNotBlank(clientIp, FIELD_CLIENT_IP);
        rateLimiter.requireIpAllowed(RateLimitScope.SIGN_IN, clientIp);
        Optional<UUID> userId = selectionTokens.verify(selectionToken);
        return TenantContext.callAsSystem(() -> {
            SessionAccess access = userId.flatMap(user -> memberships.sessionAccess(user, businessId))
                    .orElseThrow(() -> invalidSelection(userId.orElse(null), businessId, clientIp));
            IssuedTokens tokens = sessions.start(access);
            record(AuditAction.SELECT_BUSINESS, AuditOutcome.SUCCESS, access.userId(), businessId, clientIp);
            return tokens;
        });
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
            rateLimiter.reserveAttempt(email);
        } catch (CrateoException locked) {
            record(AuditAction.SIGN_IN, AuditOutcome.LOCKED_OUT, null, null, clientIp);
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
    private AppUser authenticate(String email, String password, String clientIp) {
        try {
            return checkPassword(email, password, clientIp);
        } catch (CrateoException e) {
            if (e.errorCode() == AuthErrorCode.SIGN_IN_BUSY) {
                rateLimiter.refundAttempt(email);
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
    private AppUser checkPassword(String email, String password, String clientIp) {
        Optional<AppUser> found = users.findByEmail(email);
        if (found.isEmpty()) {
            hasher.matchDummy(password);
            throw failedSignIn(null, clientIp);
        }
        AppUser user = found.get();
        if (!hasher.matches(password, user.getPasswordHash())) {
            throw failedSignIn(user.getId(), clientIp);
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
    private SignInResult openSession(AppUser user, String clientIp) {
        Map<UUID, Map<String, Role>> access = memberships.activeAccess(user.getId());
        if (access.isEmpty()) {
            record(AuditAction.SIGN_IN, AuditOutcome.NO_ACTIVE_MEMBERSHIP, user.getId(), null, clientIp);
            throw invalidCredentials();
        }
        if (access.size() > 1) {
            record(AuditAction.SIGN_IN, AuditOutcome.BUSINESS_SELECTION_REQUIRED, user.getId(), null, clientIp);
            return new SelectionRequired(selectionTokens.issue(user.getId()), sorted(access));
        }
        Map.Entry<UUID, Map<String, Role>> only = access.entrySet().iterator().next();
        SessionAccess session = new SessionAccess(user.getId(), only.getKey(), only.getValue(),
                user.getAuthVersion());
        IssuedTokens tokens = sessions.start(session);
        record(AuditAction.SIGN_IN, AuditOutcome.SUCCESS, user.getId(), only.getKey(), clientIp);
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
        record(AuditAction.SIGN_IN, AuditOutcome.INVALID_CREDENTIALS, userId, null, clientIp);
        return invalidCredentials();
    }

    /**
     * Audits a refused business selection and returns the error to throw.
     *
     * @param userId     the user, when the selection token was valid
     * @param businessId the chosen business
     * @param clientIp   the caller's IP address
     * @return {@code AUTH_INVALID_BUSINESS_SELECTION}
     */
    private CrateoException invalidSelection(@Nullable UUID userId, UUID businessId, String clientIp) {
        record(AuditAction.SELECT_BUSINESS, AuditOutcome.INVALID_SELECTION, userId, businessId, clientIp);
        return new CrateoException(AuthErrorCode.INVALID_BUSINESS_SELECTION, DETAIL_INVALID_BUSINESS_SELECTION);
    }

    /**
     * Writes one audit entry, in the caller's system scope.
     *
     * @param action     what was attempted
     * @param outcome    how it ended
     * @param userId     the user, when known
     * @param businessId the business, when known
     * @param clientIp   the caller's IP address
     */
    private void record(AuditAction action, AuditOutcome outcome, @Nullable UUID userId, @Nullable UUID businessId,
                        String clientIp) {
        audit.record(new AuditEntry(action, outcome, userId, businessId, clientIp));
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
