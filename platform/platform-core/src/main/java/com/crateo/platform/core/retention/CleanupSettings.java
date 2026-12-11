package com.crateo.platform.core.retention;

/**
 * The settings every {@code BatchedCleanupJob} takes: its schedule, how it batches, and its Redis lock. A module's
 * cleanup properties record implements it; the record's components already have these names, so it only declares
 * {@code implements CleanupSettings}. Each record keeps its own validation of the values.
 */
public interface CleanupSettings {

    /**
     * Returns when the job runs.
     *
     * @return a Spring cron expression, seconds first
     */
    String cron();

    /**
     * Returns the time zone {@code cron} is read in.
     *
     * @return a zone ID, e.g. {@code Africa/Lagos}
     */
    String zone();

    /**
     * Returns the rows each batch may change.
     *
     * @return the batch size, at least one
     */
    int batchSize();

    /**
     * Returns the batches each task may run per run; whatever is left waits for the next run.
     *
     * @return the cap, at least one
     */
    int maxBatchesPerRun();

    /**
     * Returns the job's Redis lock settings.
     *
     * @return the lock settings
     */
    RetentionProperties.Lock lock();
}
