package com.crateo.inventory.core.persistence;

import static com.crateo.inventory.core.InventoryConstants.INVENTORY_COMMAND_IDEMPOTENCY;
import static com.crateo.inventory.core.InventoryConstants.INVENTORY_CORE_PACKAGE;
import static com.crateo.inventory.core.InventoryConstants.INVENTORY_DATA_SOURCE;
import static com.crateo.inventory.core.InventoryConstants.INVENTORY_ENTITY_MANAGER_FACTORY;
import static com.crateo.inventory.core.InventoryConstants.INVENTORY_LIQUIBASE;
import static com.crateo.inventory.core.InventoryConstants.INVENTORY_MODULE;
import static com.crateo.inventory.core.InventoryConstants.INVENTORY_OUTBOX_WRITER;
import static com.crateo.inventory.core.InventoryConstants.INVENTORY_PROCESSED_EVENTS;
import static com.crateo.inventory.core.InventoryConstants.INVENTORY_TRANSACTION_MANAGER;

import com.crateo.platform.core.outbox.OutboxFactory;
import com.crateo.platform.core.outbox.OutboxWriter;
import com.crateo.platform.core.outbox.ProcessedEvents;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.idempotency.IdempotencyFactory;
import com.crateo.platform.core.persistence.ModulePersistenceFactory;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import jakarta.validation.constraints.NotNull;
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
 * The inventory module's database wiring, all built by {@code ModulePersistenceFactory}: a pool on
 * {@code crateo_inventory}, its Liquibase run, an {@code EntityManagerFactory} that only sees this module's entities,
 * and the {@code inventoryTransactionManager} that {@code @InventoryTransactional} uses. Repositories under
 * {@code com.crateo.inventory.core} are bound to these beans.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(
        basePackages = INVENTORY_CORE_PACKAGE,
        entityManagerFactoryRef = INVENTORY_ENTITY_MANAGER_FACTORY,
        transactionManagerRef = INVENTORY_TRANSACTION_MANAGER)
public class InventoryPersistenceConfig {

    private final ModulePersistenceFactory persistence;
    private final IdempotencyFactory idempotency;
    private final OutboxFactory outbox;

    /**
     * Creates the configuration.
     *
     * @param persistence the shared factory that builds each module's persistence beans
     * @param outbox      the shared factory that builds each module's outbox writer and record of processed events
     * @param idempotency the shared factory that builds each module's command idempotency
     */
    public InventoryPersistenceConfig(@NotNull ModulePersistenceFactory persistence, @NotNull OutboxFactory outbox,
                                @NotNull IdempotencyFactory idempotency) {
        this.persistence = persistence;
        this.idempotency = idempotency;
        this.outbox = outbox;
    }

    /**
     * Creates the inventory module's connection pool.
     *
     * @return the pool on {@code crateo_inventory}
     */
    @Bean(name = INVENTORY_DATA_SOURCE)
    HikariDataSource inventoryDataSource() {
        return persistence.dataSource(INVENTORY_MODULE);
    }

    /**
     * Creates the inventory module's Liquibase run, which applies its changelog at startup.
     *
     * @param dataSource the inventory pool
     * @return the Liquibase bean
     */
    @Bean(name = INVENTORY_LIQUIBASE)
    SpringLiquibase inventoryLiquibase(@Qualifier(INVENTORY_DATA_SOURCE) DataSource dataSource) {
        return persistence.liquibase(INVENTORY_MODULE, dataSource);
    }

    /**
     * Creates the inventory module's {@code EntityManagerFactory}, after Liquibase has migrated the schema.
     *
     * @param dataSource the inventory pool
     * @return the factory bean
     */
    @Bean(name = INVENTORY_ENTITY_MANAGER_FACTORY)
    @DependsOn(INVENTORY_LIQUIBASE)
    LocalContainerEntityManagerFactoryBean inventoryEntityManagerFactory(
            @Qualifier(INVENTORY_DATA_SOURCE) DataSource dataSource) {
        return persistence.entityManagerFactory(INVENTORY_MODULE, dataSource, INVENTORY_CORE_PACKAGE);
    }

    /**
     * Creates the inventory module's transaction manager.
     *
     * @param entityManagerFactory the inventory {@code EntityManagerFactory}
     * @return the transaction manager used by {@code @InventoryTransactional}
     */
    @Bean(name = INVENTORY_TRANSACTION_MANAGER)
    JpaTransactionManager inventoryTransactionManager(
            @Qualifier(INVENTORY_ENTITY_MANAGER_FACTORY) EntityManagerFactory entityManagerFactory) {
        return persistence.transactionManager(entityManagerFactory);
    }

    /**
     * Creates the inventory module's outbox writer, which writes its domain events to {@code outbox_event} inside the
     * caller's {@code @InventoryTransactional} transaction.
     *
     * @param dataSource the inventory pool
     * @return the outbox writer
     */
    @Bean(name = INVENTORY_OUTBOX_WRITER)
    OutboxWriter inventoryOutboxWriter(@Qualifier(INVENTORY_DATA_SOURCE) DataSource dataSource) {
        return outbox.outboxWriter(INVENTORY_MODULE, dataSource);
    }

    /**
     * Creates the inventory module's record of processed events, which its Kafka consumers mark inside the same
     * {@code @InventoryTransactional} transaction as their side effect.
     *
     * @param dataSource the inventory pool
     * @return the record of processed events
     */
    @Bean(name = INVENTORY_PROCESSED_EVENTS)
    ProcessedEvents inventoryProcessedEvents(@Qualifier(INVENTORY_DATA_SOURCE) DataSource dataSource) {
        return outbox.processedEvents(INVENTORY_MODULE, dataSource);
    }

    /**
     * Creates the inventory module's command idempotency, which records each command's first result in
     * {@code idempotency_record} inside the caller's {@code @InventoryTransactional} transaction.
     *
     * @param dataSource the inventory pool
     * @return the command idempotency
     */
    @Bean(name = INVENTORY_COMMAND_IDEMPOTENCY)
    CommandIdempotency inventoryCommandIdempotency(@Qualifier(INVENTORY_DATA_SOURCE) DataSource dataSource) {
        return idempotency.commandIdempotency(INVENTORY_MODULE, dataSource);
    }
}
