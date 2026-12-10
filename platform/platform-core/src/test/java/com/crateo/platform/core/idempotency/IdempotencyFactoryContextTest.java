package com.crateo.platform.core.idempotency;

import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.BLANK;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.KEY;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.MODULE;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.OPERATION;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.request;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.crateo.platform.core.config.ClockConfiguration;
import com.crateo.platform.core.idempotency.IdempotencyTestFixtures.IssueStock;
import com.crateo.platform.core.idempotency.IdempotencyTestFixtures.Issued;
import com.crateo.platform.core.retention.RetainedTable;
import jakarta.validation.ConstraintViolationException;
import javax.sql.DataSource;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests the {@code RequestHasher} and {@code IdempotencyFactory} components in a minimal Spring context, with
 * {@code ClockConfiguration} for the clock: Spring builds the hasher through its {@code @Autowired} constructor, and
 * method validation runs on the factory and on a {@code CommandIdempotency} bean built from it, as each module's
 * {@code PersistenceConfig} builds it. No database is used.
 */
class IdempotencyFactoryContextTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withBean(JsonMapper.class, () -> JsonMapper.builder().build())
            .withUserConfiguration(ClockConfiguration.class, RequestHasher.class, IdempotencyFactory.class,
                    ModuleBeans.class);

    /**
     * Verifies there is one shared {@code RequestHasher} bean.
     */
    @Test
    void providesRequestHasher() {
        runner.run(context -> assertThat(context).hasSingleBean(RequestHasher.class));
    }

    /**
     * Verifies the factory and the command idempotency bean are CGLIB proxies, which {@code @Validated} needs.
     */
    @Test
    void beansAreProxiedForMethodValidation() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(AopUtils.isCglibProxy(context.getBean(IdempotencyFactory.class))).isTrue();
            assertThat(AopUtils.isCglibProxy(context.getBean(CommandIdempotency.class))).isTrue();
        });
    }

    /**
     * Verifies the proxied bean returns its real module, pool and table, which the retention job reads. A
     * {@code final} accessor would run on the proxy's own empty fields and return {@code null}.
     */
    @Test
    void retainedRecordsPassThroughProxy() {
        runner.run(context -> {
            CommandIdempotency commandIdempotency = context.getBean(CommandIdempotency.class);
            assertThat(commandIdempotency.module()).isEqualTo(MODULE);
            assertThat(commandIdempotency.dataSource()).isNotNull();
            assertThat(commandIdempotency.retainedTable()).isEqualTo(RetainedTable.IDEMPOTENCY_RECORD);
        });
    }

    /**
     * Verifies the factory rejects a blank module through method validation.
     */
    @Test
    void factoryArgumentsAreValidated() {
        DataSource pool = mock(DataSource.class);
        runner.run(context -> {
            IdempotencyFactory idempotencyFactory = context.getBean(IdempotencyFactory.class);
            assertConstraintViolation(() -> idempotencyFactory.commandIdempotency(BLANK, pool));
        });
    }

    /**
     * Verifies {@code call} and {@code run} reject a blank operation and a {@code null} work through method validation.
     */
    @Test
    void commandArgumentsAreValidated() {
        IssueStock command = request();
        runner.run(context -> {
            CommandIdempotency commandIdempotency = context.getBean(CommandIdempotency.class);
            assertConstraintViolation(() -> commandIdempotency.call(BLANK, KEY, command, Issued.class,
                    IdempotencyTestFixtures::result));
            assertConstraintViolation(() -> commandIdempotency.run(OPERATION, KEY, command, null));
        });
    }

    /**
     * Asserts {@code call} is rejected by method validation with {@code ConstraintViolationException}.
     *
     * @param call the proxied call
     */
    private static void assertConstraintViolation(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(ConstraintViolationException.class);
    }

    /**
     * Builds a command idempotency bean from the factory, as a module's {@code PersistenceConfig} does.
     */
    @Configuration(proxyBeanMethods = false)
    static class ModuleBeans {

        /**
         * Creates the command idempotency bean on a mock pool.
         *
         * @param idempotencyFactory the shared factory
         * @return the command idempotency
         */
        @Bean
        CommandIdempotency commandIdempotency(IdempotencyFactory idempotencyFactory) {
            return idempotencyFactory.commandIdempotency(MODULE, mock(DataSource.class));
        }
    }
}
