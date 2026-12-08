package com.crateo.platform.core.retention;

import static com.crateo.platform.core.retention.RetentionConstants.RETENTION_ENABLED;
import static com.crateo.platform.core.retention.RetentionConstants.RETENTION_PROPERTIES_PREFIX;
import static com.crateo.platform.core.retention.RetentionConstants.TRUE;

import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Builds the nightly retention job, which {@code CronJobRegistry} schedules on {@code crateo.retention.cron}. It finds
 * every module's {@code RetainedRecords} beans (outbox writer, record of processed events, command idempotency) and
 * builds one {@code RetentionCleaner} per module for the tables those beans write, so no module declares anything.
 * Every app instance schedules the job; {@code CronJobRegistry}'s Redis lock lets only one of them run it at a time.
 *
 * <p>On unless {@code crateo.retention.enabled} is {@code false}, e.g. in tests that must not delete rows.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = RETENTION_PROPERTIES_PREFIX, name = RETENTION_ENABLED, havingValue = TRUE,
        matchIfMissing = true)
@EnableConfigurationProperties(RetentionProperties.class)
public class RetentionConfiguration {

    private static final Logger log = LoggerFactory.getLogger(RetentionConfiguration.class);

    /**
     * Creates the job, with one cleaner per module that has a retained table, in module-name order.
     *
     * @param records    every module's components that write a retained table
     * @param properties the bound {@code crateo.retention} settings
     * @param clock      the clock
     * @return the job
     */
    @Bean
    RetentionJob retentionJob(@NotNull ObjectProvider<RetainedRecords> records,
                              @NotNull RetentionProperties properties, @NotNull Clock clock) {
        Map<String, List<RetainedRecords>> byModule = records.orderedStream()
                .collect(Collectors.groupingBy(RetainedRecords::module, TreeMap::new, Collectors.toList()));
        return new RetentionJob(
                    byModule.values().stream()
                        .map(moduleRecords -> cleaner(moduleRecords, properties, clock))
                        .toList(),
                    properties
        );
    }

    /**
     * Builds one module's cleaner for the tables its components write, and logs them, so the startup log shows what
     * the nightly run covers.
     *
     * @param moduleRecords the module's components, at least one; all share the module's pool
     * @param properties    the bound {@code crateo.retention} settings
     * @param clock         the clock
     * @return the cleaner
     */
    private static RetentionCleaner cleaner(List<RetainedRecords> moduleRecords, RetentionProperties properties,
                                            Clock clock) {
        RetainedRecords first = moduleRecords.getFirst();
        EnumSet<RetainedTable> tables = moduleRecords.stream().map(RetainedRecords::retainedTable)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(RetainedTable.class)));
        String module = first.module();
        RetentionCleaner cleaner = new RetentionCleaner(module, first.dataSource(), tables, properties, clock);
        log.info("Retention will clean {} of module {}", tables, module);
        return cleaner;
    }
}
