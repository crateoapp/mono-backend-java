package com.crateo.order.core.config;

import static com.crateo.order.api.OrderApiConstants.ORDER_MODULE;
import static com.crateo.order.core.constant.OrderConstants.ORDER_COMMAND_IDEMPOTENCY;
import static com.crateo.order.core.constant.OrderConstants.ORDER_CORE_PACKAGE;
import static com.crateo.order.core.constant.OrderConstants.ORDER_DATA_SOURCE;
import static com.crateo.order.core.constant.OrderConstants.ORDER_ENTITY_MANAGER_FACTORY;
import static com.crateo.order.core.constant.OrderConstants.ORDER_LIQUIBASE;
import static com.crateo.order.core.constant.OrderConstants.ORDER_OUTBOX_WRITER;
import static com.crateo.order.core.constant.OrderConstants.ORDER_PROCESSED_EVENTS;
import static com.crateo.order.core.constant.OrderConstants.ORDER_TRANSACTION_MANAGER;

import com.crateo.platform.core.outbox.OutboxFactory;
import com.crateo.platform.core.outbox.OutboxWriter;
import com.crateo.platform.core.outbox.ProcessedEvents;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.idempotency.IdempotencyFactory;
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
 * The order module's database wiring, all built by {@code ModulePersistenceFactory}: a pool on
 * {@code crateo_order}, its Liquibase run, an {@code EntityManagerFactory} that only sees this module's entities,
 * and the {@code orderTransactionManager} that {@code @OrderTransactional} uses. Repositories under
 * {@code com.crateo.order.core} are bound to these beans.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(
        basePackages = ORDER_CORE_PACKAGE,
        entityManagerFactoryRef = ORDER_ENTITY_MANAGER_FACTORY,
        transactionManagerRef = ORDER_TRANSACTION_MANAGER,
        repositoryFactoryBeanClass = SystemScopedJpaRepositoryFactoryBean.class)
public class OrderPersistenceConfig {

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
    public OrderPersistenceConfig(ModulePersistenceFactory modulePersistenceFactory, OutboxFactory outboxFactory,
                                  IdempotencyFactory idempotencyFactory) {
        this.modulePersistenceFactory = modulePersistenceFactory;
        this.idempotencyFactory = idempotencyFactory;
        this.outboxFactory = outboxFactory;
    }

    /**
     * Creates the order module's connection pool.
     *
     * @return the pool on {@code crateo_order}
     */
    @Bean(name = ORDER_DATA_SOURCE)
    HikariDataSource orderDataSource() {
        return modulePersistenceFactory.dataSource(ORDER_MODULE);
    }

    /**
     * Creates the order module's Liquibase run, which applies its changelog at startup.
     *
     * @param dataSource the order pool
     * @return the Liquibase bean
     */
    @Bean(name = ORDER_LIQUIBASE)
    SpringLiquibase orderLiquibase(@Qualifier(ORDER_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.liquibase(ORDER_MODULE, dataSource);
    }

    /**
     * Creates the order module's {@code EntityManagerFactory}, after Liquibase has migrated the schema.
     *
     * @param dataSource the order pool
     * @return the factory bean
     */
    @Bean(name = ORDER_ENTITY_MANAGER_FACTORY)
    @DependsOn(ORDER_LIQUIBASE)
    LocalContainerEntityManagerFactoryBean orderEntityManagerFactory(
            @Qualifier(ORDER_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.entityManagerFactory(ORDER_MODULE, dataSource, ORDER_CORE_PACKAGE);
    }

    /**
     * Creates the order module's transaction manager.
     *
     * @param entityManagerFactory the order {@code EntityManagerFactory}
     * @return the transaction manager used by {@code @OrderTransactional}
     */
    @Bean(name = ORDER_TRANSACTION_MANAGER)
    JpaTransactionManager orderTransactionManager(
            @Qualifier(ORDER_ENTITY_MANAGER_FACTORY) EntityManagerFactory entityManagerFactory) {
        return modulePersistenceFactory.transactionManager(entityManagerFactory);
    }

    /**
     * Creates the order module's outbox writer, which writes its domain events to {@code outbox_event} inside the
     * caller's {@code @OrderTransactional} transaction.
     *
     * @param dataSource the order pool
     * @return the outbox writer
     */
    @Bean(name = ORDER_OUTBOX_WRITER)
    OutboxWriter orderOutboxWriter(@Qualifier(ORDER_DATA_SOURCE) DataSource dataSource) {
        return outboxFactory.outboxWriter(ORDER_MODULE, dataSource);
    }

    /**
     * Creates the order module's record of processed events, which its Kafka consumers mark inside the same
     * {@code @OrderTransactional} transaction as their side effect.
     *
     * @param dataSource the order pool
     * @return the record of processed events
     */
    @Bean(name = ORDER_PROCESSED_EVENTS)
    ProcessedEvents orderProcessedEvents(@Qualifier(ORDER_DATA_SOURCE) DataSource dataSource) {
        return outboxFactory.processedEvents(ORDER_MODULE, dataSource);
    }

    /**
     * Creates the order module's command idempotency, which records each command's first result in
     * {@code idempotency_record} inside the caller's {@code @OrderTransactional} transaction.
     *
     * @param dataSource the order pool
     * @return the command idempotency
     */
    @Bean(name = ORDER_COMMAND_IDEMPOTENCY)
    CommandIdempotency orderCommandIdempotency(@Qualifier(ORDER_DATA_SOURCE) DataSource dataSource) {
        return idempotencyFactory.commandIdempotency(ORDER_MODULE, dataSource);
    }
}
