package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MAX_POOL_SIZE;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MIN_IDLE;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.ALPHA;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.BLANK;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.defaultPool;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import jakarta.validation.ConstraintViolationException;
import javax.sql.DataSource;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Tests {@code PersistenceConfiguration} in a minimal Spring context: {@code crateo.db} binding (defaults and
 * startup validation) and method validation on the {@code ModulePersistenceFactory} proxy. No database is used.
 */
class PersistenceConfigurationTest {

    private static final String HOST = "crateo.db.host=localhost";
    private static final String PORT = "crateo.db.port=3306";
    private static final String URL_PARAMETERS = "crateo.db.url-parameters=";
    private static final String ALPHA_SCHEMA = "crateo.db.modules.alpha.schema=crateo_alpha";
    private static final String ALPHA_USER = "crateo.db.modules.alpha.username=crateo_alpha";
    private static final String ALPHA_PASSWORD = "crateo.db.modules.alpha.password=alpha-secret";
    private static final String PORT_TOO_LOW = "crateo.db.port=0";
    private static final String PORT_TOO_HIGH = "crateo.db.port=65536";
    private static final String POOL_TOO_LARGE = "crateo.db.modules.alpha.max-pool-size=11";
    private static final String MIN_IDLE_NEGATIVE = "crateo.db.modules.alpha.min-idle=-1";
    private static final String BLANK_SCHEMA = "crateo.db.modules.alpha.schema= ";
    private static final String BLANK_HOST = "crateo.db.host= ";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(PersistenceConfiguration.class);

    /**
     * Verifies a minimal {@code crateo.db} binds, with the {@code crateo.db.pool} timeouts and the pool sizes taking
     * their documented defaults.
     */
    @Test
    void bindsWithDefaults() {
        validRunner().run(context -> {
            assertThat(context).hasNotFailed();
            CrateoDatabaseProperties properties = context.getBean(CrateoDatabaseProperties.class);
            assertThat(properties.pool()).isEqualTo(defaultPool());
            assertThat(properties.module(ALPHA).maxPoolSize()).isEqualTo(Integer.parseInt(DEFAULT_MAX_POOL_SIZE));
            assertThat(properties.module(ALPHA).minIdle()).isEqualTo(Integer.parseInt(DEFAULT_MIN_IDLE));
        });
    }

    /**
     * Verifies an out-of-range or blank setting stops startup with a {@code BindValidationException}.
     *
     * @param invalidProperty the property that overrides a valid value
     */
    @ParameterizedTest
    @ValueSource(strings = {PORT_TOO_LOW, PORT_TOO_HIGH, POOL_TOO_LARGE, MIN_IDLE_NEGATIVE, BLANK_SCHEMA, BLANK_HOST})
    void rejectsInvalidSetting(String invalidProperty) {
        validRunner().withPropertyValues(invalidProperty).run(context ->
                assertThat(context).getFailure().rootCause().isInstanceOf(BindValidationException.class));
    }

    /**
     * Verifies startup fails when {@code crateo.db.modules} is absent, since every module needs its own settings.
     */
    @Test
    void rejectsMissingModules() {
        runner.withPropertyValues(HOST, PORT, URL_PARAMETERS).run(context ->
                assertThat(context).getFailure().rootCause().isInstanceOf(BindValidationException.class));
    }

    /**
     * Verifies the {@code ModulePersistenceFactory} bean is a CGLIB proxy, which {@code @Validated} needs.
     */
    @Test
    void factoryIsProxiedForMethodValidation() {
        validRunner().run(context ->
                assertThat(AopUtils.isCglibProxy(context.getBean(ModulePersistenceFactory.class))).isTrue());
    }

    /**
     * Verifies {@code dataSource} rejects a blank module through method validation.
     */
    @Test
    void dataSourceArgumentsAreValidated() {
        validRunner().run(context -> {
            ModulePersistenceFactory modulePersistenceFactory = context.getBean(ModulePersistenceFactory.class);
            assertConstraintViolation(() -> modulePersistenceFactory.dataSource(BLANK));
        });
    }

    /**
     * Verifies {@code liquibase} rejects a {@code null} data source through method validation.
     */
    @Test
    void liquibaseArgumentsAreValidated() {
        validRunner().run(context -> {
            ModulePersistenceFactory modulePersistenceFactory = context.getBean(ModulePersistenceFactory.class);
            assertConstraintViolation(() -> modulePersistenceFactory.liquibase(ALPHA, null));
        });
    }

    /**
     * Verifies {@code entityManagerFactory} rejects a blank {@code packageToScan} through method validation.
     */
    @Test
    void entityManagerFactoryArgumentsAreValidated() {
        DataSource dataSource = mock(DataSource.class);
        validRunner().run(context -> {
            ModulePersistenceFactory modulePersistenceFactory = context.getBean(ModulePersistenceFactory.class);
            assertConstraintViolation(() -> modulePersistenceFactory.entityManagerFactory(ALPHA, dataSource, BLANK));
        });
    }

    /**
     * Verifies {@code transactionManager} rejects a {@code null} {@code EntityManagerFactory} through method
     * validation.
     */
    @Test
    void transactionManagerArgumentsAreValidated() {
        validRunner().run(context -> {
            ModulePersistenceFactory modulePersistenceFactory = context.getBean(ModulePersistenceFactory.class);
            assertConstraintViolation(() -> modulePersistenceFactory.transactionManager(null));
        });
    }

    /**
     * Returns the runner with a minimal valid {@code crateo.db}: the server and one module, {@code alpha}.
     *
     * @return the configured runner
     */
    private ApplicationContextRunner validRunner() {
        return runner.withPropertyValues(HOST, PORT, URL_PARAMETERS, ALPHA_SCHEMA, ALPHA_USER, ALPHA_PASSWORD);
    }

    /**
     * Asserts {@code call} is rejected by method validation with {@code ConstraintViolationException}.
     *
     * @param call the proxied factory call
     */
    private static void assertConstraintViolation(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(ConstraintViolationException.class);
    }
}
