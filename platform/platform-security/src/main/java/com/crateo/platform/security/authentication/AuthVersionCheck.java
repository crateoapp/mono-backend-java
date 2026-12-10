package com.crateo.platform.security.authentication;

import static com.crateo.platform.core.cache.CacheConstants.MIN_CACHE_TIMEOUT_MILLIS;
import static com.crateo.platform.security.SecurityConstants.AUTH_VERSION_KEY_FORMAT;
import static com.crateo.platform.security.SecurityConstants.FIELD_TIMEOUT;
import static com.crateo.platform.security.SecurityConstants.MSG_TOKEN_REVOKED;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.cache.CachingTemplateService;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.validation.annotation.Validated;

/**
 * Immediate revocation (design doc §8): when a user is deactivated or their roles change, AuthModule bumps the user's
 * authorization version in Redis, and a token issued at an older version is refused, so the client refreshes to get
 * the new claims or is signed out.
 *
 * <p>Redis is never the source of truth. When it can't answer (down, slower than {@code timeout}, or holding something
 * that isn't a number), the token is accepted and revocation falls back to the 15-minute token lifetime, as the design
 * doc accepts; {@code CachingTemplateService} logs the failure. One Redis read per authenticated request, bounded by
 * {@code timeout} ({@code crateo.security.revocation.timeout}), which applies to this read only.
 *
 * <p>{@code @Validated}: Spring checks the method constraints through a proxy, so this stays a plain non-final class.
 * A class, not a record: it is a service, and a record would expose its {@code CachingTemplateService} through an
 * accessor and give it meaningless {@code equals} and {@code toString}.
 */
@Validated
public class AuthVersionCheck {

    private static final Logger log = LoggerFactory.getLogger(AuthVersionCheck.class);

    private final CachingTemplateService cachingTemplateService;
    private final boolean enabled;
    private final Duration timeout;

    /**
     * Creates the check.
     *
     * @param cachingTemplateService reads the stored version
     * @param enabled                {@code false} accepts every token without asking Redis
     * @param timeout                how long to wait for Redis before accepting the token
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code timeout} is under
     *                         {@code MIN_CACHE_TIMEOUT_MILLIS}, which the template would refuse on every request
     */
    public AuthVersionCheck(CachingTemplateService cachingTemplateService, boolean enabled, Duration timeout) {
        Guards.requireAtLeast(timeout.toMillis(), MIN_CACHE_TIMEOUT_MILLIS, FIELD_TIMEOUT);
        this.cachingTemplateService = cachingTemplateService;
        this.enabled = enabled;
        this.timeout = timeout;
    }

    /**
     * Refuses {@code principal}'s token when AuthModule has bumped the user's authorization version since it was
     * issued. Accepts it when the check is off, when Redis holds no version for the user, or when Redis can't answer
     * within {@code timeout}.
     *
     * @param principal the user the token describes
     * @throws ConstraintViolationException when {@code principal} is null
     * @throws InvalidBearerTokenException  when the stored version is newer than the token's {@code authVersion}
     */
    public void requireCurrent(@NotNull CrateoPrincipal principal) {
        if (!enabled) {
            return;
        }
        String key = cachingTemplateService.getKey(String.format(AUTH_VERSION_KEY_FORMAT, principal.userId()));
        Optional<Long> current = cachingTemplateService.get(key, Long.class, timeout);
        if (current.isPresent() && current.get() > principal.authVersion()) {
            log.debug("Refused a revoked token of user {}", principal.userId());
            throw new InvalidBearerTokenException(MSG_TOKEN_REVOKED);
        }
    }
}
