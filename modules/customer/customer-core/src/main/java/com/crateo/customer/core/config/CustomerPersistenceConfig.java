package com.crateo.customer.core.config;

import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_COMMAND_IDEMPOTENCY;
import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_CORE_PACKAGE;
import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_DATA_SOURCE;
import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_ENTITY_MANAGER_FACTORY;
import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_LIQUIBASE;
import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_MODULE;
import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_OUTBOX_WRITER;
import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_PROCESSED_EVENTS;
import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_TRANSACTION_MANAGER;

import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.idempotency.IdempotencyFactory;
import com.crateo.platform.core.outbox.OutboxFactory;
import com.crateo.platform.core.outbox.OutboxWriter;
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
 * The customer module's database wiring, all built by {@code ModulePersistenceFactory}: a pool on
 * {@code crateo_customer}, its Liquibase run, an {@code EntityManagerFactory} that only sees this module's entities,
 * and the {@code customerTransactionManager} that {@code @CustomerTransactional} uses. Repositories under
 * {@code com.crateo.customer.core} are bound to these beans.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(
        basePackages = CUSTOMER_CORE_PACKAGE,
        entityManagerFactoryRef = CUSTOMER_ENTITY_MANAGER_FACTORY,
        transactionManagerRef = CUSTOMER_TRANSACTION_MANAGER,
        repositoryFactoryBeanClass = SystemScopedJpaRepositoryFactoryBean.class)
public class CustomerPersistenceConfig {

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
    public CustomerPersistenceConfig(ModulePersistenceFactory modulePersistenceFactory, OutboxFactory outboxFactory,
                                     IdempotencyFactory idempotencyFactory) {
        this.modulePersistenceFactory = modulePersistenceFactory;
        this.idempotencyFactory = idempotencyFactory;
        this.outboxFactory = outboxFactory;
    }

    /**
     * Creates the customer module's connection pool.
     *
     * @return the pool on {@code crateo_customer}
     */
    @Bean(name = CUSTOMER_DATA_SOURCE)
    HikariDataSource customerDataSource() {
        return modulePersistenceFactory.dataSource(CUSTOMER_MODULE);
    }

    /**
     * Creates the customer module's Liquibase run, which applies its changelog at startup.
     *
     * @param dataSource the customer pool
     * @return the Liquibase bean
     */
    @Bean(name = CUSTOMER_LIQUIBASE)
    SpringLiquibase customerLiquibase(@Qualifier(CUSTOMER_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.liquibase(CUSTOMER_MODULE, dataSource);
    }

    /**
     * Creates the customer module's {@code EntityManagerFactory}, after Liquibase has migrated the schema.
     *
     * @param dataSource the customer pool
     * @return the factory bean
     */
    @Bean(name = CUSTOMER_ENTITY_MANAGER_FACTORY)
    @DependsOn(CUSTOMER_LIQUIBASE)
    LocalContainerEntityManagerFactoryBean customerEntityManagerFactory(
            @Qualifier(CUSTOMER_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.entityManagerFactory(CUSTOMER_MODULE, dataSource, CUSTOMER_CORE_PACKAGE);
    }

    /**
     * Creates the customer module's transaction manager.
     *
     * @param entityManagerFactory the customer {@code EntityManagerFactory}
     * @return the transaction manager used by {@code @CustomerTransactional}
     */
    @Bean(name = CUSTOMER_TRANSACTION_MANAGER)
    JpaTransactionManager customerTransactionManager(
            @Qualifier(CUSTOMER_ENTITY_MANAGER_FACTORY) EntityManagerFactory entityManagerFactory) {
        return modulePersistenceFactory.transactionManager(entityManagerFactory);
    }

    /**
     * Creates the customer module's outbox writer, which writes its domain events to {@code outbox_event} inside the
     * caller's {@code @CustomerTransactional} transaction.
     *
     * @param dataSource the customer pool
     * @return the outbox writer
     */
    @Bean(name = CUSTOMER_OUTBOX_WRITER)
    OutboxWriter customerOutboxWriter(@Qualifier(CUSTOMER_DATA_SOURCE) DataSource dataSource) {
        return outboxFactory.outboxWriter(CUSTOMER_MODULE, dataSource);
    }

    /**
     * Creates the customer module's record of processed events, which its Kafka consumers mark inside the same
     * {@code @CustomerTransactional} transaction as their side effect.
     *
     * @param dataSource the customer pool
     * @return the record of processed events
     */
    @Bean(name = CUSTOMER_PROCESSED_EVENTS)
    ProcessedEvents customerProcessedEvents(@Qualifier(CUSTOMER_DATA_SOURCE) DataSource dataSource) {
        return outboxFactory.processedEvents(CUSTOMER_MODULE, dataSource);
    }

    /**
     * Creates the customer module's command idempotency, which records each command's first result in
     * {@code idempotency_record} inside the caller's {@code @CustomerTransactional} transaction.
     *
     * @param dataSource the customer pool
     * @return the command idempotency
     */
    @Bean(name = CUSTOMER_COMMAND_IDEMPOTENCY)
    CommandIdempotency customerCommandIdempotency(@Qualifier(CUSTOMER_DATA_SOURCE) DataSource dataSource) {
        return idempotencyFactory.commandIdempotency(CUSTOMER_MODULE, dataSource);
    }
}
