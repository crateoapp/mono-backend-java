package com.crateo.auth.core.config;

import static com.crateo.auth.core.constant.AuthConstants.AUTH_COMMAND_IDEMPOTENCY;
import static com.crateo.auth.core.constant.AuthConstants.AUTH_CORE_PACKAGE;
import static com.crateo.auth.core.constant.AuthConstants.AUTH_DATA_SOURCE;
import static com.crateo.auth.core.constant.AuthConstants.AUTH_ENTITY_MANAGER_FACTORY;
import static com.crateo.auth.core.constant.AuthConstants.AUTH_LIQUIBASE;
import static com.crateo.auth.core.constant.AuthConstants.AUTH_MODULE;
import static com.crateo.auth.core.constant.AuthConstants.AUTH_OUTBOX_WRITER;
import static com.crateo.auth.core.constant.AuthConstants.AUTH_TRANSACTION_MANAGER;

import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.idempotency.IdempotencyFactory;
import com.crateo.platform.core.outbox.OutboxFactory;
import com.crateo.platform.core.outbox.OutboxWriter;
import com.crateo.platform.core.persistence.ModulePersistenceFactory;
import com.crateo.platform.core.persistence.SystemScopedJpaRepositoryFactoryBean;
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
        transactionManagerRef = AUTH_TRANSACTION_MANAGER,
        repositoryFactoryBeanClass = SystemScopedJpaRepositoryFactoryBean.class)
public class AuthPersistenceConfig {

    private final ModulePersistenceFactory modulePersistenceFactory;
    private final IdempotencyFactory idempotencyFactory;
    private final OutboxFactory outboxFactory;

    /**
     * Creates the configuration.
     *
     * @param modulePersistenceFactory the shared factory that builds each module's persistence beans
     * @param outboxFactory            the shared factory that builds each module's outbox writer and record of
     *                                 processed events
     * @param idempotencyFactory       the shared factory that builds each module's command idempotency
     */
    public AuthPersistenceConfig(ModulePersistenceFactory modulePersistenceFactory, OutboxFactory outboxFactory,
                                 IdempotencyFactory idempotencyFactory) {
        this.modulePersistenceFactory = modulePersistenceFactory;
        this.idempotencyFactory = idempotencyFactory;
        this.outboxFactory = outboxFactory;
    }

    /**
     * Creates the auth module's connection pool.
     *
     * @return the pool on {@code crateo_auth}
     */
    @Bean(name = AUTH_DATA_SOURCE)
    HikariDataSource authDataSource() {
        return modulePersistenceFactory.dataSource(AUTH_MODULE);
    }

    /**
     * Creates the auth module's Liquibase run, which applies its changelog at startup.
     *
     * @param dataSource the auth pool
     * @return the Liquibase bean
     */
    @Bean(name = AUTH_LIQUIBASE)
    SpringLiquibase authLiquibase(@Qualifier(AUTH_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.liquibase(AUTH_MODULE, dataSource);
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
        return modulePersistenceFactory.entityManagerFactory(AUTH_MODULE, dataSource, AUTH_CORE_PACKAGE);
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
        return modulePersistenceFactory.transactionManager(entityManagerFactory);
    }

    /**
     * Creates the auth module's outbox writer, which writes its domain events to {@code outbox_event} inside the
     * caller's {@code @AuthTransactional} transaction.
     *
     * @param dataSource the auth pool
     * @return the outbox writer
     */
    @Bean(name = AUTH_OUTBOX_WRITER)
    OutboxWriter authOutboxWriter(@Qualifier(AUTH_DATA_SOURCE) DataSource dataSource) {
        return outboxFactory.outboxWriter(AUTH_MODULE, dataSource);
    }

    /**
     * Creates the auth module's command idempotency, which records each command's first result in
     * {@code idempotency_record} inside the caller's {@code @AuthTransactional} transaction.
     *
     * @param dataSource the auth pool
     * @return the command idempotency
     */
    @Bean(name = AUTH_COMMAND_IDEMPOTENCY)
    CommandIdempotency authCommandIdempotency(@Qualifier(AUTH_DATA_SOURCE) DataSource dataSource) {
        return idempotencyFactory.commandIdempotency(AUTH_MODULE, dataSource);
    }
}
