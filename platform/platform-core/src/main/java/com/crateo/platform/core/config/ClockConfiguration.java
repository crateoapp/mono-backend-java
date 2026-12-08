package com.crateo.platform.core.config;

import java.time.Clock;
import org.jspecify.annotations.NonNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exposes the one {@code Clock} every platform feature stamps times with (outbox events, processed markers,
 * idempotency records), so time is always UTC and tests can replace it with a fixed clock.
 */
@Configuration(proxyBeanMethods = false)
public class ClockConfiguration {

    /**
     * Creates the system clock in UTC; tests replace it with a fixed one.
     *
     * @return the clock
     */
    @Bean
    @NonNull Clock clock() {
        return Clock.systemUTC();
    }
}
