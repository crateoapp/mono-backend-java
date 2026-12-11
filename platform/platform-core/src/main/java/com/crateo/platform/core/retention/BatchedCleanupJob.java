package com.crateo.platform.core.retention;

import static com.crateo.platform.core.retention.RetentionConstants.NO_EXPIRED_ROWS;

import com.crateo.platform.core.job.ScheduledCronJob;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;

/**
 * Base for a module's nightly cleanup job: it takes the schedule, batching and lock from {@code CleanupSettings}, and
 * runs each task through {@code purge}, in short batches until one comes back short or {@code max-batches-per-run} is
 * reached. Whatever is left waits for the next run. A database failure is logged and ends that task only, so a job
 * with several tasks still runs the others.
 *
 * <p>A subclass supplies {@code name()} and {@code run()}: it picks its cut-off once per run, enters the tenant scope
 * its tables need, and calls {@code purge} once per task.
 */
public abstract class BatchedCleanupJob extends ScheduledCronJob {

    private final Logger log = LoggerFactory.getLogger(getClass());
    private final int batchSize;
    private final int maxBatchesPerRun;

    /**
     * Fixes the job's schedule, batching and lock from {@code settings}.
     *
     * @param settings the module's cleanup settings
     * @throws java.time.DateTimeException when {@code settings.zone()} is not a valid time zone
     */
    protected BatchedCleanupJob(CleanupSettings settings) {
        super(settings.cron(), ZoneId.of(settings.zone()), settings.lock().ttl(), settings.lock().attempts(),
                settings.lock().retryDelay(), settings.lock().retryMultiplier());
        this.batchSize = settings.batchSize();
        this.maxBatchesPerRun = settings.maxBatchesPerRun();
    }

    /**
     * Runs {@code step} until it changes fewer rows than a full batch, or {@code max-batches-per-run} is reached, then
     * logs the total under the subclass's logger, whose name identifies the job. Each batch is its own short
     * transaction, so batches already done stay done when a later one fails. A database failure is logged with the
     * rows changed so far and ends this task only; the next run carries on.
     *
     * @param task what the task cleans, for the log, e.g. {@code expired refresh tokens}
     * @param step changes up to the given number of rows and returns how many it changed
     */
    protected final void purge(String task, BatchStep step) {
        int total = NO_EXPIRED_ROWS;
        try {
            for (int batches = 0; batches < maxBatchesPerRun; batches++) {
                int changed = step.apply(batchSize);
                total += changed;
                if (changed < batchSize) {
                    break;
                }
            }
            log.info("Cleanup of {} changed {} rows", task, total);
        } catch (DataAccessException e) {
            log.error("Cleanup of {} failed after {} rows; the next run retries it", task, total, e);
        }
    }
}
