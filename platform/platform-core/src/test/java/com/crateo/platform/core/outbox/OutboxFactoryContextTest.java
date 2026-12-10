package com.crateo.platform.core.outbox;

import static com.crateo.platform.core.outbox.OutboxTestFixtures.CONSUMER;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.MODULE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.config.ClockConfiguration;
import com.crateo.platform.core.retention.RetainedRecords;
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
 * Tests the {@code OutboxFactory} component in a minimal Spring context, with {@code ClockConfiguration} for the
 * clock: the factory, and method validation on the factory and on writer and record beans built from it, as each
 * module's {@code PersistenceConfig} builds them. No database is used.
 */
class OutboxFactoryContextTest {

    private static final String BLANK = "   ";
    private static final long NEGATIVE_VERSION = -1L;

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withBean(JsonMapper.class, () -> JsonMapper.builder().build())
            .withUserConfiguration(ClockConfiguration.class, OutboxFactory.class, ModuleBeans.class);

    /**
     * Verifies the factory, writer and record beans are CGLIB proxies, which {@code @Validated} needs.
     */
    @Test
    void beansAreProxiedForMethodValidation() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(AopUtils.isCglibProxy(context.getBean(OutboxFactory.class))).isTrue();
            assertThat(AopUtils.isCglibProxy(context.getBean(OutboxWriter.class))).isTrue();
            assertThat(AopUtils.isCglibProxy(context.getBean(ProcessedEvents.class))).isTrue();
        });
    }

    /**
     * Verifies the proxied beans return their real module, pool and table, which the retention job reads. A
     * {@code final} accessor would run on the proxy's own empty fields and return {@code null}.
     */
    @Test
    void retainedRecordsPassThroughProxy() {
        runner.run(context -> {
            assertRetained(context.getBean(OutboxWriter.class), RetainedTable.OUTBOX_EVENT);
            assertRetained(context.getBean(ProcessedEvents.class), RetainedTable.PROCESSED_EVENT);
        });
    }

    /**
     * Asserts {@code records} returns the module, a pool and {@code table}.
     *
     * @param records the proxied bean
     * @param table   its table
     */
    private static void assertRetained(RetainedRecords records, RetainedTable table) {
        assertThat(records.module()).isEqualTo(MODULE);
        assertThat(records.dataSource()).isNotNull();
        assertThat(records.retainedTable()).isEqualTo(table);
    }

    /**
     * Verifies the factory rejects a blank module through method validation.
     */
    @Test
    void factoryArgumentsAreValidated() {
        runner.run(context -> {
            OutboxFactory outboxFactory = context.getBean(OutboxFactory.class);
            assertConstraintViolation(() -> outboxFactory.outboxWriter(BLANK, mock(DataSource.class)));
            assertConstraintViolation(() -> outboxFactory.processedEvents(MODULE, null));
        });
    }

    /**
     * Verifies the writer bean rejects a {@code null} event and a negative version through method validation.
     */
    @Test
    void writerArgumentsAreValidated() {
        runner.run(context -> {
            OutboxWriter outboxWriter = context.getBean(OutboxWriter.class);
            assertConstraintViolation(() -> outboxWriter.write(null, 0L));
            assertConstraintViolation(() -> outboxWriter.write(OutboxTestFixtures.event(), NEGATIVE_VERSION));
        });
    }

    /**
     * Verifies the record bean rejects a blank consumer and a {@code null} event ID through method validation.
     */
    @Test
    void processedEventsArgumentsAreValidated() {
        runner.run(context -> {
            ProcessedEvents processedEvents = context.getBean(ProcessedEvents.class);
            assertConstraintViolation(() -> processedEvents.markProcessed(BLANK, Ids.newId()));
            assertConstraintViolation(() -> processedEvents.markProcessed(CONSUMER, null));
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
     * Builds a writer and a record bean from the factory, as a module's {@code PersistenceConfig} does.
     */
    @Configuration(proxyBeanMethods = false)
    static class ModuleBeans {

        /**
         * Creates the writer bean on a mock pool.
         *
         * @param outboxFactory the shared factory
         * @return the writer
         */
        @Bean
        OutboxWriter outboxWriter(OutboxFactory outboxFactory) {
            return outboxFactory.outboxWriter(MODULE, mock(DataSource.class));
        }

        /**
         * Creates the record bean on a mock pool.
         *
         * @param outboxFactory the shared factory
         * @return the record of processed events
         */
        @Bean
        ProcessedEvents processedEvents(OutboxFactory outboxFactory) {
            return outboxFactory.processedEvents(MODULE, mock(DataSource.class));
        }
    }
}
