package com.crateo.platform.core.persistence;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Binds {@code crateo.db} and exposes the {@code ModulePersistenceFactory} that each module's persistence
 * configuration uses. Defines no {@code DataSource} itself: there is deliberately no shared or primary database.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CrateoDatabaseProperties.class)
public class PersistenceConfiguration {

    /**
     * Creates the shared {@code ModulePersistenceFactory}.
     *
     * @param properties the bound {@code crateo.db} settings
     * @return the factory
     */
    @Bean
    ModulePersistenceFactory modulePersistenceFactory(@NotNull CrateoDatabaseProperties properties) {
        return new ModulePersistenceFactory(properties);
    }
}
