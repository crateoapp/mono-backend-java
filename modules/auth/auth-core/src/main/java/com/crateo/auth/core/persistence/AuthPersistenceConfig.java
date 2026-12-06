package com.crateo.auth.core.persistence;

import static com.crateo.auth.core.AuthConstants.AUTH_CORE_PACKAGE;
import static com.crateo.auth.core.AuthConstants.AUTH_DATA_SOURCE;
import static com.crateo.auth.core.AuthConstants.AUTH_ENTITY_MANAGER_FACTORY;
import static com.crateo.auth.core.AuthConstants.AUTH_LIQUIBASE;
import static com.crateo.auth.core.AuthConstants.AUTH_MODULE;
import static com.crateo.auth.core.AuthConstants.AUTH_TRANSACTION_MANAGER;

import com.crateo.platform.core.persistence.ModulePersistenceFactory;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import javax.sql.DataSource;
import liquibase.integration.spring.SpringLiquibase;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;

/**
 * The auth module's database wiring, all built by {@code ModulePersistenceFactory}: a pool on
 * {@code crateo_auth}, its Liquibase run, an {@code EntityManagerFactory} that only sees this module's entities,
 * and the {@code authTransactionManager} that {@code @AuthTransactional} uses. Repositories under
 * {@code com.crateo.auth.core} are bound to these beans.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(
        basePackages = AUTH_CORE_PACKAGE,
        entityManagerFactoryRef = AUTH_ENTITY_MANAGER_FACTORY,
        transactionManagerRef = AUTH_TRANSACTION_MANAGER)
public class AuthPersistenceConfig {

    private final ModulePersistenceFactory persistence;

    /**
     * Creates the configuration.
     *
     * @param persistence the shared factory that builds each module's persistence beans
     */
    public AuthPersistenceConfig(ModulePersistenceFactory persistence) {
        this.persistence = persistence;
    }

    /**
     * Creates the auth module's connection pool.
     *
     * @return the pool on {@code crateo_auth}
     */
    @Bean(name = AUTH_DATA_SOURCE)
    HikariDataSource authDataSource() {
        return persistence.dataSource(AUTH_MODULE);
    }

    /**
     * Creates the auth module's Liquibase run, which applies its changelog at startup.
     *
     * @param dataSource the auth pool
     * @return the Liquibase bean
     */
    @Bean(name = AUTH_LIQUIBASE)
    SpringLiquibase authLiquibase(@Qualifier(AUTH_DATA_SOURCE) DataSource dataSource) {
        return persistence.liquibase(AUTH_MODULE, dataSource);
    }

    /**
     * Creates the auth module's {@code EntityManagerFactory}, after Liquibase has migrated the schema.
     *
     * @param dataSource the auth pool
     * @return the factory bean
     */
    @Bean(name = AUTH_ENTITY_MANAGER_FACTORY)
    @DependsOn(AUTH_LIQUIBASE)
    LocalContainerEntityManagerFactoryBean authEntityManagerFactory(
            @Qualifier(AUTH_DATA_SOURCE) DataSource dataSource) {
        return persistence.entityManagerFactory(AUTH_MODULE, dataSource, AUTH_CORE_PACKAGE);
    }

    /**
     * Creates the auth module's transaction manager.
     *
     * @param entityManagerFactory the auth {@code EntityManagerFactory}
     * @return the transaction manager used by {@code @AuthTransactional}
     */
    @Bean(name = AUTH_TRANSACTION_MANAGER)
    JpaTransactionManager authTransactionManager(
            @Qualifier(AUTH_ENTITY_MANAGER_FACTORY) EntityManagerFactory entityManagerFactory) {
        return persistence.transactionManager(entityManagerFactory);
    }
}
