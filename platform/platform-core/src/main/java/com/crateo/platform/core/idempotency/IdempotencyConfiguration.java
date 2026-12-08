package com.crateo.platform.core.idempotency;

import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * Exposes the shared {@code RequestHasher} and the {@code IdempotencyFactory} that command-taking modules use to build
 * their {@code CommandIdempotency}. The {@code Clock} comes from {@code ClockConfiguration}.
 */
@Configuration(proxyBeanMethods = false)
public class IdempotencyConfiguration {

    /**
     * Creates the SHA-256 request hasher on Spring Boot's Jackson mapper.
     *
     * @param jsonMapper Spring Boot's Jackson mapper
     * @return the request hasher
     */
    @Bean
    RequestHasher requestHasher(@NotNull JsonMapper jsonMapper) {
        return new RequestHasher(jsonMapper);
    }

    /**
     * Creates the shared {@code IdempotencyFactory}.
     *
     * @param jsonMapper    Spring Boot's Jackson mapper
     * @param requestHasher the request hasher
     * @param clock         the clock
     * @return the factory
     */
    @Bean
    IdempotencyFactory idempotencyFactory(@NotNull JsonMapper jsonMapper, @NotNull RequestHasher requestHasher,
                                          @NotNull Clock clock) {
        return new IdempotencyFactory(jsonMapper, requestHasher, clock);
    }
}
