package com.crateo.storage.core.config;

import static com.crateo.storage.core.constant.StorageConstants.STORAGE_COMMAND_IDEMPOTENCY;
import static com.crateo.storage.core.constant.StorageConstants.STORAGE_CORE_PACKAGE;
import static com.crateo.storage.core.constant.StorageConstants.STORAGE_DATA_SOURCE;
import static com.crateo.storage.core.constant.StorageConstants.STORAGE_ENTITY_MANAGER_FACTORY;
import static com.crateo.storage.core.constant.StorageConstants.STORAGE_LIQUIBASE;
import static com.crateo.storage.core.constant.StorageConstants.STORAGE_MODULE;
import static com.crateo.storage.core.constant.StorageConstants.STORAGE_TRANSACTION_MANAGER;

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
 * The storage module's database wiring, all built by {@code ModulePersistenceFactory}: a pool on
 * {@code crateo_storage}, its Liquibase run, an {@code EntityManagerFactory} that only sees this module's entities,
 * the {@code storageTransactionManager} that {@code @StorageTransactional} uses, and its command idempotency.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(
        basePackages = STORAGE_CORE_PACKAGE,
        entityManagerFactoryRef = STORAGE_ENTITY_MANAGER_FACTORY,
        transactionManagerRef = STORAGE_TRANSACTION_MANAGER,
        repositoryFactoryBeanClass = SystemScopedJpaRepositoryFactoryBean.class)
public class StoragePersistenceConfig {

    private final ModulePersistenceFactory modulePersistenceFactory;
    private final IdempotencyFactory idempotencyFactory;

    /**
     * Creates the configuration.
     *
     * @param modulePersistenceFactory the shared factory that builds each module's persistence beans
     * @param idempotencyFactory       the shared factory that builds each module's command idempotency
     */
    public StoragePersistenceConfig(
            ModulePersistenceFactory modulePersistenceFactory,
            IdempotencyFactory idempotencyFactory
    ) {
        this.modulePersistenceFactory = modulePersistenceFactory;
        this.idempotencyFactory = idempotencyFactory;
    }

    /**
     * Creates the storage module's connection pool.
     *
     * @return the pool on {@code crateo_storage}
     */
    @Bean(name = STORAGE_DATA_SOURCE)
    HikariDataSource storageDataSource() {
        return modulePersistenceFactory.dataSource(STORAGE_MODULE);
    }

    /**
     * Creates the storage module's Liquibase run, which applies its changelog at startup.
     *
     * @param dataSource the storage pool
     * @return the Liquibase bean
     */
    @Bean(name = STORAGE_LIQUIBASE)
    SpringLiquibase storageLiquibase(@Qualifier(STORAGE_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.liquibase(STORAGE_MODULE, dataSource);
    }

    /**
     * Creates the storage module's {@code EntityManagerFactory}, after Liquibase has migrated the schema.
     *
     * @param dataSource the storage pool
     * @return the factory bean
     */
    @Bean(name = STORAGE_ENTITY_MANAGER_FACTORY)
    @DependsOn(STORAGE_LIQUIBASE)
    LocalContainerEntityManagerFactoryBean storageEntityManagerFactory(
            @Qualifier(STORAGE_DATA_SOURCE) DataSource dataSource
    ) {
        return modulePersistenceFactory.entityManagerFactory(STORAGE_MODULE, dataSource, STORAGE_CORE_PACKAGE);
    }

    /**
     * Creates the storage module's transaction manager.
     *
     * @param entityManagerFactory the storage {@code EntityManagerFactory}
     * @return the transaction manager used by {@code @StorageTransactional}
     */
    @Bean(name = STORAGE_TRANSACTION_MANAGER)
    JpaTransactionManager storageTransactionManager(
            @Qualifier(STORAGE_ENTITY_MANAGER_FACTORY) EntityManagerFactory entityManagerFactory
    ) {
        return modulePersistenceFactory.transactionManager(entityManagerFactory);
    }

    /**
     * Creates the storage module's command idempotency, which records each command's first result in
     * {@code idempotency_record} inside the caller's {@code @StorageTransactional} transaction.
     *
     * @param dataSource the storage pool
     * @return the command idempotency
     */
    @Bean(name = STORAGE_COMMAND_IDEMPOTENCY)
    CommandIdempotency storageCommandIdempotency(@Qualifier(STORAGE_DATA_SOURCE) DataSource dataSource) {
        return idempotencyFactory.commandIdempotency(STORAGE_MODULE, dataSource);
    }
}
