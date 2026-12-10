package com.crateo.transaction.core.persistence;

import static com.crateo.transaction.core.TransactionConstants.TRANSACTION_COMMAND_IDEMPOTENCY;
import static com.crateo.transaction.core.TransactionConstants.TRANSACTION_CORE_PACKAGE;
import static com.crateo.transaction.core.TransactionConstants.TRANSACTION_DATA_SOURCE;
import static com.crateo.transaction.core.TransactionConstants.TRANSACTION_ENTITY_MANAGER_FACTORY;
import static com.crateo.transaction.core.TransactionConstants.TRANSACTION_LIQUIBASE;
import static com.crateo.transaction.core.TransactionConstants.TRANSACTION_MODULE;
import static com.crateo.transaction.core.TransactionConstants.TRANSACTION_OUTBOX_WRITER;
import static com.crateo.transaction.core.TransactionConstants.TRANSACTION_PROCESSED_EVENTS;
import static com.crateo.transaction.core.TransactionConstants.TRANSACTION_TRANSACTION_MANAGER;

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
 * The transaction module's database wiring, all built by {@code ModulePersistenceFactory}: a pool on
 * {@code crateo_txn}, its Liquibase run, an {@code EntityManagerFactory} that only sees this module's entities,
 * and the {@code transactionTransactionManager} that {@code @TransactionTransactional} uses. Repositories under
 * {@code com.crateo.transaction.core} are bound to these beans.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(
        basePackages = TRANSACTION_CORE_PACKAGE,
        entityManagerFactoryRef = TRANSACTION_ENTITY_MANAGER_FACTORY,
        transactionManagerRef = TRANSACTION_TRANSACTION_MANAGER,
        repositoryFactoryBeanClass = SystemScopedJpaRepositoryFactoryBean.class)
public class TransactionPersistenceConfig {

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
    public TransactionPersistenceConfig(ModulePersistenceFactory modulePersistenceFactory,
                                        OutboxFactory outboxFactory, IdempotencyFactory idempotencyFactory) {
        this.modulePersistenceFactory = modulePersistenceFactory;
        this.idempotencyFactory = idempotencyFactory;
        this.outboxFactory = outboxFactory;
    }

    /**
     * Creates the transaction module's connection pool.
     *
     * @return the pool on {@code crateo_txn}
     */
    @Bean(name = TRANSACTION_DATA_SOURCE)
    HikariDataSource transactionDataSource() {
        return modulePersistenceFactory.dataSource(TRANSACTION_MODULE);
    }

    /**
     * Creates the transaction module's Liquibase run, which applies its changelog at startup.
     *
     * @param dataSource the transaction pool
     * @return the Liquibase bean
     */
    @Bean(name = TRANSACTION_LIQUIBASE)
    SpringLiquibase transactionLiquibase(@Qualifier(TRANSACTION_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.liquibase(TRANSACTION_MODULE, dataSource);
    }

    /**
     * Creates the transaction module's {@code EntityManagerFactory}, after Liquibase has migrated the schema.
     *
     * @param dataSource the transaction pool
     * @return the factory bean
     */
    @Bean(name = TRANSACTION_ENTITY_MANAGER_FACTORY)
    @DependsOn(TRANSACTION_LIQUIBASE)
    LocalContainerEntityManagerFactoryBean transactionEntityManagerFactory(
            @Qualifier(TRANSACTION_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.entityManagerFactory(TRANSACTION_MODULE, dataSource, TRANSACTION_CORE_PACKAGE);
    }

    /**
     * Creates the transaction module's transaction manager.
     *
     * @param entityManagerFactory the transaction {@code EntityManagerFactory}
     * @return the transaction manager used by {@code @TransactionTransactional}
     */
    @Bean(name = TRANSACTION_TRANSACTION_MANAGER)
    JpaTransactionManager transactionTransactionManager(
            @Qualifier(TRANSACTION_ENTITY_MANAGER_FACTORY) EntityManagerFactory entityManagerFactory) {
        return modulePersistenceFactory.transactionManager(entityManagerFactory);
    }

    /**
     * Creates the transaction module's outbox writer, which writes its domain events to {@code outbox_event} inside the
     * caller's {@code @TransactionTransactional} transaction.
     *
     * @param dataSource the transaction pool
     * @return the outbox writer
     */
    @Bean(name = TRANSACTION_OUTBOX_WRITER)
    OutboxWriter transactionOutboxWriter(@Qualifier(TRANSACTION_DATA_SOURCE) DataSource dataSource) {
        return outboxFactory.outboxWriter(TRANSACTION_MODULE, dataSource);
    }

    /**
     * Creates the transaction module's record of processed events, which its Kafka consumers mark inside the same
     * {@code @TransactionTransactional} transaction as their side effect.
     *
     * @param dataSource the transaction pool
     * @return the record of processed events
     */
    @Bean(name = TRANSACTION_PROCESSED_EVENTS)
    ProcessedEvents transactionProcessedEvents(@Qualifier(TRANSACTION_DATA_SOURCE) DataSource dataSource) {
        return outboxFactory.processedEvents(TRANSACTION_MODULE, dataSource);
    }

    /**
     * Creates the transaction module's command idempotency, which records each command's first result in
     * {@code idempotency_record} inside the caller's {@code @TransactionTransactional} transaction.
     *
     * @param dataSource the transaction pool
     * @return the command idempotency
     */
    @Bean(name = TRANSACTION_COMMAND_IDEMPOTENCY)
    CommandIdempotency transactionCommandIdempotency(@Qualifier(TRANSACTION_DATA_SOURCE) DataSource dataSource) {
        return idempotencyFactory.commandIdempotency(TRANSACTION_MODULE, dataSource);
    }
}
