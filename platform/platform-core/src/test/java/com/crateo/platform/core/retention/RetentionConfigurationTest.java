package com.crateo.platform.core.retention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.platform.core.config.ClockConfiguration;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Tests {@code RetentionConfiguration} in a minimal Spring context: the job is built from every {@code RetainedRecords}
 * bean with one cleaner per module, it is on unless {@code crateo.retention.enabled} is {@code false}, and a context
 * without retained tables still starts.
 */
class RetentionConfigurationTest {

    private static final String DISABLED = "crateo.retention.enabled=false";
    private static final String ENABLED = "crateo.retention.enabled=true";
    private static final String ALPHA = "alpha";
    private static final String BETA = "beta";
    private static final String NO_CONNECTION = "no connection";
    private static final String ALPHA_OUTBOX = "alphaOutbox";
    private static final String ALPHA_PROCESSED = "alphaProcessed";
    private static final String BETA_IDEMPOTENCY = "betaIdempotency";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(ClockConfiguration.class, RetentionConfiguration.class);

    /**
     * Verifies the job and its settings exist when {@code enabled} is missing or {@code true}.
     */
    @Test
    void onByDefaultAndWhenEnabled() {
        runner.run(context -> assertThat(context).hasSingleBean(RetentionJob.class)
                .hasSingleBean(RetentionProperties.class));
        runner.withPropertyValues(ENABLED).run(context -> assertThat(context).hasSingleBean(RetentionJob.class));
    }

    /**
     * Verifies {@code enabled=false} leaves out the job and its settings.
     */
    @Test
    void offWhenDisabled() {
        runner.withPropertyValues(DISABLED).run(context -> assertThat(context).doesNotHaveBean(RetentionJob.class)
                .doesNotHaveBean(RetentionProperties.class));
    }

    /**
     * Verifies a context without retained tables gets a job that does nothing.
     */
    @Test
    void jobWithoutRetainedTablesDoesNothing() {
        runner.run(context -> assertThatNoException()
                .isThrownBy(context.getBean(RetentionJob.class)::run));
    }

    /**
     * Verifies one cleaner per module: {@code alpha}'s two components share one cleaner, so its pool is asked for a
     * connection once (the first delete fails, ending that module's purge), and {@code beta}'s pool once too.
     *
     * @throws SQLException never; declared by the mocked {@code getConnection}
     */
    @Test
    void buildsOneCleanerPerModule() throws SQLException {
        DataSource alpha = failingPool();
        DataSource beta = failingPool();

        runner.withBean(ALPHA_OUTBOX, RetainedRecords.class, () -> records(ALPHA, alpha, RetainedTable.OUTBOX_EVENT))
                .withBean(ALPHA_PROCESSED, RetainedRecords.class,
                        () -> records(ALPHA, alpha, RetainedTable.PROCESSED_EVENT))
                .withBean(BETA_IDEMPOTENCY, RetainedRecords.class,
                        () -> records(BETA, beta, RetainedTable.IDEMPOTENCY_RECORD))
                .run(context -> context.getBean(RetentionJob.class).run());

        verify(alpha, times(1)).getConnection();
        verify(beta, times(1)).getConnection();
    }

    /**
     * Returns a pool that can't give a connection.
     *
     * @return the pool
     * @throws SQLException never; declared by the mocked {@code getConnection}
     */
    private static DataSource failingPool() throws SQLException {
        DataSource pool = mock(DataSource.class);
        when(pool.getConnection()).thenThrow(new SQLException(NO_CONNECTION));
        return pool;
    }

    /**
     * Returns a component of {@code module} that writes {@code table}.
     *
     * @param module     the module
     * @param dataSource the module's pool
     * @param table      the table
     * @return the component
     */
    private static RetainedRecords records(String module, DataSource dataSource, RetainedTable table) {
        RetainedRecords records = mock(RetainedRecords.class);
        when(records.module()).thenReturn(module);
        when(records.dataSource()).thenReturn(dataSource);
        when(records.retainedTable()).thenReturn(table);
        return records;
    }
}
