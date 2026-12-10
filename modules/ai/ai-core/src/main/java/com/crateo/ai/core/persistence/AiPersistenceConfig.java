package com.crateo.ai.core.persistence;

import static com.crateo.ai.core.AiConstants.AI_CORE_PACKAGE;
import static com.crateo.ai.core.AiConstants.AI_DATA_SOURCE;
import static com.crateo.ai.core.AiConstants.AI_ENTITY_MANAGER_FACTORY;
import static com.crateo.ai.core.AiConstants.AI_LIQUIBASE;
import static com.crateo.ai.core.AiConstants.AI_MODULE;
import static com.crateo.ai.core.AiConstants.AI_TRANSACTION_MANAGER;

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
 * The AI module's database wiring, all built by {@code ModulePersistenceFactory}: a pool on
 * {@code crateo_ai}, its Liquibase run, an {@code EntityManagerFactory} that only sees this module's entities,
 * and the {@code aiTransactionManager} that {@code @AiTransactional} uses. Repositories under
 * {@code com.crateo.ai.core} are bound to these beans.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(
        basePackages = AI_CORE_PACKAGE,
        entityManagerFactoryRef = AI_ENTITY_MANAGER_FACTORY,
        transactionManagerRef = AI_TRANSACTION_MANAGER,
        repositoryFactoryBeanClass = SystemScopedJpaRepositoryFactoryBean.class)
public class AiPersistenceConfig {

    private final ModulePersistenceFactory modulePersistenceFactory;

    /**
     * Creates the configuration.
     *
     * @param modulePersistenceFactory the shared factory that builds each module's persistence beans
     */
    public AiPersistenceConfig(ModulePersistenceFactory modulePersistenceFactory) {
        this.modulePersistenceFactory = modulePersistenceFactory;
    }

    /**
     * Creates the AI module's connection pool.
     *
     * @return the pool on {@code crateo_ai}
     */
    @Bean(name = AI_DATA_SOURCE)
    HikariDataSource aiDataSource() {
        return modulePersistenceFactory.dataSource(AI_MODULE);
    }

    /**
     * Creates the AI module's Liquibase run, which applies its changelog at startup.
     *
     * @param dataSource the AI pool
     * @return the Liquibase bean
     */
    @Bean(name = AI_LIQUIBASE)
    SpringLiquibase aiLiquibase(@Qualifier(AI_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.liquibase(AI_MODULE, dataSource);
    }

    /**
     * Creates the AI module's {@code EntityManagerFactory}, after Liquibase has migrated the schema.
     *
     * @param dataSource the AI pool
     * @return the factory bean
     */
    @Bean(name = AI_ENTITY_MANAGER_FACTORY)
    @DependsOn(AI_LIQUIBASE)
    LocalContainerEntityManagerFactoryBean aiEntityManagerFactory(
            @Qualifier(AI_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.entityManagerFactory(AI_MODULE, dataSource, AI_CORE_PACKAGE);
    }

    /**
     * Creates the AI module's transaction manager.
     *
     * @param entityManagerFactory the AI {@code EntityManagerFactory}
     * @return the transaction manager used by {@code @AiTransactional}
     */
    @Bean(name = AI_TRANSACTION_MANAGER)
    JpaTransactionManager aiTransactionManager(
            @Qualifier(AI_ENTITY_MANAGER_FACTORY) EntityManagerFactory entityManagerFactory) {
        return modulePersistenceFactory.transactionManager(entityManagerFactory);
    }
}
