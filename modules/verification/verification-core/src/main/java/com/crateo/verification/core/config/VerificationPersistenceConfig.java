package com.crateo.verification.core.config;

import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_COMMAND_IDEMPOTENCY;
import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_CORE_PACKAGE;
import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_DATA_SOURCE;
import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_ENTITY_MANAGER_FACTORY;
import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_LIQUIBASE;
import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_MODULE;
import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_TRANSACTION_MANAGER;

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
 * The verification module's database wiring, all built by {@code ModulePersistenceFactory}: a pool on
 * {@code crateo_verification}, its Liquibase run, an {@code EntityManagerFactory} that only sees this module's
 * entities, and the {@code verificationTransactionManager} that {@code @VerificationTransactional} uses.
 * Repositories under {@code com.crateo.verification.core} are bound to these beans.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(
        basePackages = VERIFICATION_CORE_PACKAGE,
        entityManagerFactoryRef = VERIFICATION_ENTITY_MANAGER_FACTORY,
        transactionManagerRef = VERIFICATION_TRANSACTION_MANAGER,
        repositoryFactoryBeanClass = SystemScopedJpaRepositoryFactoryBean.class)
public class VerificationPersistenceConfig {

    private final ModulePersistenceFactory modulePersistenceFactory;
    private final IdempotencyFactory idempotencyFactory;

    /**
     * Creates the configuration.
     *
     * @param modulePersistenceFactory the shared factory that builds each module's persistence beans
     * @param idempotencyFactory       the shared factory that builds each module's command idempotency
     */
    public VerificationPersistenceConfig(ModulePersistenceFactory modulePersistenceFactory,
                                         IdempotencyFactory idempotencyFactory) {
        this.modulePersistenceFactory = modulePersistenceFactory;
        this.idempotencyFactory = idempotencyFactory;
    }

    /**
     * Creates the verification module's connection pool.
     *
     * @return the pool on {@code crateo_verification}
     */
    @Bean(name = VERIFICATION_DATA_SOURCE)
    HikariDataSource verificationDataSource() {
        return modulePersistenceFactory.dataSource(VERIFICATION_MODULE);
    }

    /**
     * Creates the verification module's Liquibase run, which applies its changelog at startup.
     *
     * @param dataSource the verification pool
     * @return the Liquibase bean
     */
    @Bean(name = VERIFICATION_LIQUIBASE)
    SpringLiquibase verificationLiquibase(@Qualifier(VERIFICATION_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.liquibase(VERIFICATION_MODULE, dataSource);
    }

    /**
     * Creates the verification module's {@code EntityManagerFactory}, after Liquibase has migrated the schema.
     *
     * @param dataSource the verification pool
     * @return the factory bean
     */
    @Bean(name = VERIFICATION_ENTITY_MANAGER_FACTORY)
    @DependsOn(VERIFICATION_LIQUIBASE)
    LocalContainerEntityManagerFactoryBean verificationEntityManagerFactory(
            @Qualifier(VERIFICATION_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.entityManagerFactory(VERIFICATION_MODULE, dataSource,
                VERIFICATION_CORE_PACKAGE);
    }

    /**
     * Creates the verification module's transaction manager.
     *
     * @param entityManagerFactory the verification {@code EntityManagerFactory}
     * @return the transaction manager used by {@code @VerificationTransactional}
     */
    @Bean(name = VERIFICATION_TRANSACTION_MANAGER)
    JpaTransactionManager verificationTransactionManager(
            @Qualifier(VERIFICATION_ENTITY_MANAGER_FACTORY) EntityManagerFactory entityManagerFactory) {
        return modulePersistenceFactory.transactionManager(entityManagerFactory);
    }

    /**
     * Creates the verification module's command idempotency, which records each command's first result in
     * {@code idempotency_record} inside the caller's {@code @VerificationTransactional} transaction.
     *
     * @param dataSource the verification pool
     * @return the command idempotency
     */
    @Bean(name = VERIFICATION_COMMAND_IDEMPOTENCY)
    CommandIdempotency verificationCommandIdempotency(@Qualifier(VERIFICATION_DATA_SOURCE) DataSource dataSource) {
        return idempotencyFactory.commandIdempotency(VERIFICATION_MODULE, dataSource);
    }
}
