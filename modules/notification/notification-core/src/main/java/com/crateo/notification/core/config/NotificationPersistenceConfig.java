package com.crateo.notification.core.config;

import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_COMMAND_IDEMPOTENCY;
import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_CORE_PACKAGE;
import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_DATA_SOURCE;
import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_ENTITY_MANAGER_FACTORY;
import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_LIQUIBASE;
import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_MODULE;
import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_PROCESSED_EVENTS;
import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_TRANSACTION_MANAGER;

import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.idempotency.IdempotencyFactory;
import com.crateo.platform.core.outbox.OutboxFactory;
import com.crateo.platform.core.outbox.ProcessedEvents;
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
 * The notification module's database wiring, all built by {@code ModulePersistenceFactory}: a pool on
 * {@code crateo_notification}, its Liquibase run, an {@code EntityManagerFactory} that only sees this module's
 * entities, and the {@code notificationTransactionManager} that {@code @NotificationTransactional} uses.
 * Repositories under {@code com.crateo.notification.core} are bound to these beans.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(
        basePackages = NOTIFICATION_CORE_PACKAGE,
        entityManagerFactoryRef = NOTIFICATION_ENTITY_MANAGER_FACTORY,
        transactionManagerRef = NOTIFICATION_TRANSACTION_MANAGER,
        repositoryFactoryBeanClass = SystemScopedJpaRepositoryFactoryBean.class)
public class NotificationPersistenceConfig {

    private final ModulePersistenceFactory modulePersistenceFactory;
    private final OutboxFactory outboxFactory;
    private final IdempotencyFactory idempotencyFactory;

    /**
     * Creates the configuration.
     *
     * @param outboxFactory            the shared factory that builds each module's outbox writer and record of
     *                                 processed events
     * @param idempotencyFactory       the shared factory that builds each module's command idempotency
     * @param modulePersistenceFactory the shared factory that builds each module's persistence beans
     */
    public NotificationPersistenceConfig(
            OutboxFactory outboxFactory,
            IdempotencyFactory idempotencyFactory,
            ModulePersistenceFactory modulePersistenceFactory
    ) {
        this.modulePersistenceFactory = modulePersistenceFactory;
        this.outboxFactory = outboxFactory;
        this.idempotencyFactory = idempotencyFactory;
    }

    /**
     * Creates the notification module's connection pool.
     *
     * @return the pool on {@code crateo_notification}
     */
    @Bean(name = NOTIFICATION_DATA_SOURCE)
    HikariDataSource notificationDataSource() {
        return modulePersistenceFactory.dataSource(NOTIFICATION_MODULE);
    }

    /**
     * Creates the notification module's Liquibase run, which applies its changelog at startup.
     *
     * @param dataSource the notification pool
     * @return the Liquibase bean
     */
    @Bean(name = NOTIFICATION_LIQUIBASE)
    SpringLiquibase notificationLiquibase(@Qualifier(NOTIFICATION_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.liquibase(NOTIFICATION_MODULE, dataSource);
    }

    /**
     * Creates the notification module's {@code EntityManagerFactory}, after Liquibase has migrated the schema.
     *
     * @param dataSource the notification pool
     * @return the factory bean
     */
    @Bean(name = NOTIFICATION_ENTITY_MANAGER_FACTORY)
    @DependsOn(NOTIFICATION_LIQUIBASE)
    LocalContainerEntityManagerFactoryBean notificationEntityManagerFactory(
            @Qualifier(NOTIFICATION_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.entityManagerFactory(NOTIFICATION_MODULE, dataSource,
                NOTIFICATION_CORE_PACKAGE);
    }

    /**
     * Creates the notification module's transaction manager.
     *
     * @param entityManagerFactory the notification {@code EntityManagerFactory}
     * @return the transaction manager used by {@code @NotificationTransactional}
     */
    @Bean(name = NOTIFICATION_TRANSACTION_MANAGER)
    JpaTransactionManager notificationTransactionManager(
            @Qualifier(NOTIFICATION_ENTITY_MANAGER_FACTORY) EntityManagerFactory entityManagerFactory) {
        return modulePersistenceFactory.transactionManager(entityManagerFactory);
    }

    /**
     * Creates the notification module's record of processed events, which its Kafka consumers mark inside the same
     * {@code @NotificationTransactional} transaction as their side effect.
     *
     * @param dataSource the notification pool
     * @return the record of processed events
     */
    @Bean(name = NOTIFICATION_PROCESSED_EVENTS)
    ProcessedEvents notificationProcessedEvents(@Qualifier(NOTIFICATION_DATA_SOURCE) DataSource dataSource) {
        return outboxFactory.processedEvents(NOTIFICATION_MODULE, dataSource);
    }

    /**
     * Creates the notification module's command idempotency, which records each command's first result in
     * {@code idempotency_record} inside the caller's {@code @NotificationTransactional} transaction.
     *
     * @param dataSource the notification pool
     * @return the command idempotency
     */
    @Bean(name = NOTIFICATION_COMMAND_IDEMPOTENCY)
    CommandIdempotency notificationCommandIdempotency(@Qualifier(NOTIFICATION_DATA_SOURCE) DataSource dataSource) {
        return idempotencyFactory.commandIdempotency(NOTIFICATION_MODULE, dataSource);
    }
}
