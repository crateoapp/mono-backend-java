package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_CONNECTION_TIMEOUT;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_IDLE_TIMEOUT;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_LEAK_DETECTION_THRESHOLD;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MAX_LIFETIME;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Connection-pool timeouts shared by every module's pool, bound from {@code crateo.db.pool}. Values are durations such
 * as {@code 5s} or {@code 10m}; Hikari rejects out-of-range values when the pool is created, so a bad value stops
 * startup.
 *
 * @param connectionTimeout      how long a caller waits for a free connection before failing; short, so an
 *                               exhausted pool returns an error quickly instead of piling up waiting requests
 * @param idleTimeout            how long a connection above {@code minIdle} may sit unused before it is closed
 * @param maxLifetime            the oldest a connection may get before it is replaced; must stay well under MySQL's
 *                               {@code wait_timeout}
 * @param leakDetectionThreshold how long a connection may be held before Hikari logs a possible leak with a stack
 *                               trace; {@code 0s} turns it off
 */
public record PoolProperties(
        @DefaultValue(DEFAULT_CONNECTION_TIMEOUT) @NotNull Duration connectionTimeout,
        @DefaultValue(DEFAULT_IDLE_TIMEOUT) @NotNull Duration idleTimeout,
        @DefaultValue(DEFAULT_MAX_LIFETIME) @NotNull Duration maxLifetime,
        @DefaultValue(DEFAULT_LEAK_DETECTION_THRESHOLD) @NotNull Duration leakDetectionThreshold
) {
}
