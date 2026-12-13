package com.crateo.auth.core.component;

import static com.crateo.auth.core.constant.session.TokenConstants.AUTH_VERSION_WRITE_TIMEOUT_MILLIS;
import static com.crateo.platform.security.SecurityConstants.AUTH_VERSION_KEY_FORMAT;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.platform.core.cache.CachingTemplateService;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Holds each user's authorization version in Redis ({@code crateo:auth:av:<userId>}), which the security filter
 * compares with an access token's {@code av} claim.
 */
@Component
@Validated
public class AuthVersionStore {

    private static final Logger log = LoggerFactory.getLogger(AuthVersionStore.class);
    private static final Duration AUTH_VERSION_WRITE_TIMEOUT = Duration.ofMillis(AUTH_VERSION_WRITE_TIMEOUT_MILLIS);

    private final Duration ttl;
    private final CachingTemplateService cachingTemplateService;

    /**
     * Creates the store.
     *
     * @param properties             the access-token lifetime, for how long Redis keeps a version
     * @param cachingTemplateService the Redis client
     */
    public AuthVersionStore(AuthProperties properties, CachingTemplateService cachingTemplateService) {
        this.ttl = properties.tokens().accessTtl();
        this.cachingTemplateService = cachingTemplateService;
    }

    /**
     * Raises {@code userId}'s stored version to {@code authVersion} for one access-token lifetime, so every access
     * token issued before is refused. Never lowers it. A failure is logged, not thrown.
     *
     * @param userId      the user
     * @param authVersion the version after the change
     * @throws jakarta.validation.ConstraintViolationException when {@code userId} is null or {@code authVersion} is
     *                                                         negative
     */
    public void raise(@NotNull UUID userId, @PositiveOrZero long authVersion) {
        String key = cachingTemplateService.getKey(String.format(AUTH_VERSION_KEY_FORMAT, userId));
        if (!cachingTemplateService.setIfGreater(authVersion, key, ttl, AUTH_VERSION_WRITE_TIMEOUT)) {
            log.error("Could not store authorization version {} of user {}: older access tokens work until they expire",
                    authVersion, userId);
        }
    }
}
