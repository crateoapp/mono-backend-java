package com.crateo.platform.core.outbox;

import static com.crateo.platform.core.outbox.OutboxTestFixtures.CONSUMER;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.MODULE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.crateo.platform.contracts.id.Ids;
import jakarta.validation.ConstraintViolationException;
import java.time.Clock;
import java.time.ZoneOffset;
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
 * Tests {@code OutboxConfiguration} in a minimal Spring context: the UTC clock, the factory, and method validation on
 * the factory and on writer and record beans built from it, as each module's {@code PersistenceConfig} builds them.
 * No database is used.
 */
class OutboxConfigurationTest {

    private static final String BLANK = "   ";
    private static final long NEGATIVE_VERSION = -1L;

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withBean(JsonMapper.class, () -> JsonMapper.builder().build())
            .withUserConfiguration(OutboxConfiguration.class, ModuleBeans.class);

    /**
     * Verifies the clock is in UTC.
     */
    @Test
    void clockIsUtc() {
        runner.run(context -> assertThat(context.getBean(Clock.class).getZone()).isEqualTo(ZoneOffset.UTC));
    }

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
     * Verifies the factory rejects a blank module through method validation.
     */
    @Test
    void factoryArgumentsAreValidated() {
        runner.run(context -> {
            OutboxFactory factory = context.getBean(OutboxFactory.class);
            assertConstraintViolation(() -> factory.outboxWriter(BLANK, mock(DataSource.class)));
            assertConstraintViolation(() -> factory.processedEvents(MODULE, null));
        });
    }

    /**
     * Verifies the writer bean rejects a {@code null} event and a negative version through method validation.
     */
    @Test
    void writerArgumentsAreValidated() {
        runner.run(context -> {
            OutboxWriter writer = context.getBean(OutboxWriter.class);
            assertConstraintViolation(() -> writer.write(null, 0L));
            assertConstraintViolation(() -> writer.write(OutboxTestFixtures.event(), NEGATIVE_VERSION));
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
         * @param factory the shared factory
         * @return the writer
         */
        @Bean
        OutboxWriter outboxWriter(OutboxFactory factory) {
            return factory.outboxWriter(MODULE, mock(DataSource.class));
        }

        /**
         * Creates the record bean on a mock pool.
         *
         * @param factory the shared factory
         * @return the record of processed events
         */
        @Bean
        ProcessedEvents processedEvents(OutboxFactory factory) {
            return factory.processedEvents(MODULE, mock(DataSource.class));
        }
    }
}
