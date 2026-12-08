package com.crateo.platform.security.authentication;

import static com.crateo.platform.security.SecurityConstants.AUTH_VERSION_KEY_FORMAT;
import static com.crateo.platform.security.SecurityConstants.FIELD_PRINCIPAL;
import static com.crateo.platform.security.SecurityConstants.FIELD_REDIS;
import static com.crateo.platform.security.SecurityConstants.MSG_TOKEN_REVOKED;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

/**
 * Immediate revocation (design doc §8): when a user is deactivated or their roles change, AuthModule bumps the user's
 * authorization version in Redis, and a token issued at an older version is refused, so the client refreshes to get
 * the new claims or is signed out.
 *
 * <p>Redis is never the source of truth. When it can't answer (down, slow, or holding something that isn't a number),
 * the token is accepted and revocation falls back to the 15-minute token lifetime, as the design doc accepts. One
 * Redis read per authenticated request; Redis's command timeout bounds how long it can take.
 *
 * <p>A class, not a record: it is a service, and a record would expose its {@code StringRedisTemplate} through an
 * accessor and give it meaningless {@code equals} and {@code toString}.
 */
@SuppressWarnings("ClassCanBeRecord")
public class AuthVersionCheck {

    private static final Logger log = LoggerFactory.getLogger(AuthVersionCheck.class);

    private final StringRedisTemplate redis;
    private final boolean enabled;

    /**
     * Creates the check.
     *
     * @param redis   the Redis client
     * @param enabled {@code false} accepts every token without asking Redis
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code redis} is null
     */
    public AuthVersionCheck(@NotNull StringRedisTemplate redis, boolean enabled) {
        Guards.requireNonNull(redis, FIELD_REDIS);
        this.redis = redis;
        this.enabled = enabled;
    }

    /**
     * Refuses {@code principal}'s token when AuthModule has bumped the user's authorization version since it was
     * issued. Accepts it when the check is off, when Redis holds no version for the user, or when Redis can't answer.
     *
     * @param principal the user the token describes
     * @throws CrateoException             with {@code COMMON_VALIDATION_FAILED} when {@code principal} is null
     * @throws InvalidBearerTokenException when the stored version is newer than the token's {@code authVersion}
     */
    public void requireCurrent(@NotNull CrateoPrincipal principal) {
        Guards.requireNonNull(principal, FIELD_PRINCIPAL);
        if (!enabled) {
            return;
        }
        Optional<Long> current = currentVersion(principal.userId());
        if (current.isPresent() && current.get() > principal.authVersion()) {
            log.debug("Refused a revoked token of user {}", principal.userId());
            throw new InvalidBearerTokenException(MSG_TOKEN_REVOKED);
        }
    }

    /**
     * Reads the user's current authorization version from Redis.
     *
     * @param userId the user
     * @return the version, or empty when none is stored or Redis can't answer
     */
    private Optional<Long> currentVersion(UUID userId) {
        try {
            return Optional.ofNullable(redis.opsForValue().get(String.format(AUTH_VERSION_KEY_FORMAT, userId)))
                    .map(Long::parseLong);
        } catch (DataAccessException | NumberFormatException e) {
            log.warn("Could not read the authorization version of user {}; accepting the token: {}", userId,
                    e.toString());
            return Optional.empty();
        }
    }
}
