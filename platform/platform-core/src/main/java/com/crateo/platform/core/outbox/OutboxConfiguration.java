package com.crateo.platform.core.outbox;

import com.crateo.platform.core.actor.CurrentActor;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * Exposes the shared {@code OutboxFactory} that producing and consuming modules use to build their outbox writer and
 * record of processed events. The {@code Clock} comes from {@code ClockConfiguration}.
 */
@Configuration(proxyBeanMethods = false)
public class OutboxConfiguration {

    /**
     * Creates the shared {@code OutboxFactory}.
     *
     * @param jsonMapper   Spring Boot's Jackson mapper
     * @param clock        the clock
     * @param currentActor the {@code CurrentActor} bean, if one exists
     * @return the factory
     */
    @Bean
    OutboxFactory outboxFactory(@NotNull JsonMapper jsonMapper, @NotNull Clock clock,
                                @NotNull ObjectProvider<CurrentActor> currentActor) {
        return new OutboxFactory(jsonMapper, clock, currentActor);
    }
}
