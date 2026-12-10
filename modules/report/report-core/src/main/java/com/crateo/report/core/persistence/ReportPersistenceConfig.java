package com.crateo.report.core.persistence;

import static com.crateo.report.core.ReportConstants.REPORT_CORE_PACKAGE;
import static com.crateo.report.core.ReportConstants.REPORT_DATA_SOURCE;
import static com.crateo.report.core.ReportConstants.REPORT_ENTITY_MANAGER_FACTORY;
import static com.crateo.report.core.ReportConstants.REPORT_LIQUIBASE;
import static com.crateo.report.core.ReportConstants.REPORT_MODULE;
import static com.crateo.report.core.ReportConstants.REPORT_PROCESSED_EVENTS;
import static com.crateo.report.core.ReportConstants.REPORT_TRANSACTION_MANAGER;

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
 * The report module's database wiring, all built by {@code ModulePersistenceFactory}: a pool on
 * {@code crateo_report}, its Liquibase run, an {@code EntityManagerFactory} that only sees this module's entities,
 * and the {@code reportTransactionManager} that {@code @ReportTransactional} uses. Repositories under
 * {@code com.crateo.report.core} are bound to these beans.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(
        basePackages = REPORT_CORE_PACKAGE,
        entityManagerFactoryRef = REPORT_ENTITY_MANAGER_FACTORY,
        transactionManagerRef = REPORT_TRANSACTION_MANAGER,
        repositoryFactoryBeanClass = SystemScopedJpaRepositoryFactoryBean.class)
public class ReportPersistenceConfig {

    private final ModulePersistenceFactory modulePersistenceFactory;
    private final OutboxFactory outboxFactory;

    /**
     * Creates the configuration.
     *
     * @param modulePersistenceFactory the shared factory that builds each module's persistence beans
     * @param outboxFactory            the shared factory that builds each module's outbox writer and record of
     *                                 processed events
     */
    public ReportPersistenceConfig(ModulePersistenceFactory modulePersistenceFactory, OutboxFactory outboxFactory) {
        this.modulePersistenceFactory = modulePersistenceFactory;
        this.outboxFactory = outboxFactory;
    }

    /**
     * Creates the report module's connection pool.
     *
     * @return the pool on {@code crateo_report}
     */
    @Bean(name = REPORT_DATA_SOURCE)
    HikariDataSource reportDataSource() {
        return modulePersistenceFactory.dataSource(REPORT_MODULE);
    }

    /**
     * Creates the report module's Liquibase run, which applies its changelog at startup.
     *
     * @param dataSource the report pool
     * @return the Liquibase bean
     */
    @Bean(name = REPORT_LIQUIBASE)
    SpringLiquibase reportLiquibase(@Qualifier(REPORT_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.liquibase(REPORT_MODULE, dataSource);
    }

    /**
     * Creates the report module's {@code EntityManagerFactory}, after Liquibase has migrated the schema.
     *
     * @param dataSource the report pool
     * @return the factory bean
     */
    @Bean(name = REPORT_ENTITY_MANAGER_FACTORY)
    @DependsOn(REPORT_LIQUIBASE)
    LocalContainerEntityManagerFactoryBean reportEntityManagerFactory(
            @Qualifier(REPORT_DATA_SOURCE) DataSource dataSource) {
        return modulePersistenceFactory.entityManagerFactory(REPORT_MODULE, dataSource, REPORT_CORE_PACKAGE);
    }

    /**
     * Creates the report module's transaction manager.
     *
     * @param entityManagerFactory the report {@code EntityManagerFactory}
     * @return the transaction manager used by {@code @ReportTransactional}
     */
    @Bean(name = REPORT_TRANSACTION_MANAGER)
    JpaTransactionManager reportTransactionManager(
            @Qualifier(REPORT_ENTITY_MANAGER_FACTORY) EntityManagerFactory entityManagerFactory) {
        return modulePersistenceFactory.transactionManager(entityManagerFactory);
    }

    /**
     * Creates the report module's record of processed events, which its Kafka consumers mark inside the same
     * {@code @ReportTransactional} transaction as their side effect.
     *
     * @param dataSource the report pool
     * @return the record of processed events
     */
    @Bean(name = REPORT_PROCESSED_EVENTS)
    ProcessedEvents reportProcessedEvents(@Qualifier(REPORT_DATA_SOURCE) DataSource dataSource) {
        return outboxFactory.processedEvents(REPORT_MODULE, dataSource);
    }
}
