package com.crateo.platform.core.job;

import static com.crateo.platform.core.job.JobConstants.FIELD_JOBS;
import static com.crateo.platform.core.job.JobConstants.FIELD_JOB_LOCK;
import static com.crateo.platform.core.job.JobConstants.JOB_NAME_PATTERN;
import static com.crateo.platform.core.job.JobConstants.MAX_JOB_LOCK_ATTEMPTS;
import static com.crateo.platform.core.job.JobConstants.MAX_JOB_LOCK_RETRY_DELAY;
import static com.crateo.platform.core.job.JobConstants.MIN_JOB_LOCK_ATTEMPTS;
import static com.crateo.platform.core.job.JobConstants.MIN_JOB_LOCK_RETRY_MULTIPLIER;
import static com.crateo.platform.core.job.JobConstants.MIN_JOB_LOCK_TTL;
import static com.crateo.platform.core.job.JobConstants.MIN_JOB_LOCK_TTL_SECONDS;
import static com.crateo.platform.core.job.JobConstants.MSG_JOB_BLANK_LOCK_KEY;
import static com.crateo.platform.core.job.JobConstants.MSG_JOB_DUPLICATE_NAME;
import static com.crateo.platform.core.job.JobConstants.MSG_JOB_INVALID_CRON;
import static com.crateo.platform.core.job.JobConstants.MSG_JOB_INVALID_LOCK_ATTEMPTS;
import static com.crateo.platform.core.job.JobConstants.MSG_JOB_INVALID_LOCK_RETRY_DELAY;
import static com.crateo.platform.core.job.JobConstants.MSG_JOB_INVALID_LOCK_RETRY_MULTIPLIER;
import static com.crateo.platform.core.job.JobConstants.MSG_JOB_INVALID_LOCK_TTL;
import static com.crateo.platform.core.job.JobConstants.MSG_JOB_INVALID_NAME;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.scheduling.support.CronTrigger;

/**
 * The one place cron jobs are scheduled: every {@code CronJob} bean, from {@code platform-core} or any module, is
 * registered on its own cron expression and zone. Each registration is logged, so the startup log lists everything that
 * runs on a schedule.
 *
 * <p>Every job is checked before any is scheduled: its name is upper-case SNAKE_CASE and unique, its cron expression
 * is valid, and its lock settings are in range. The first bad value stops startup with the job's name.
 *
 * <p>Every run goes through {@code LockedJobRun}: only the instance that takes the job's Redis lock runs it, and the
 * run is logged with its duration, or its failure, instead of losing it.
 */
@EnableScheduling
@Configuration(proxyBeanMethods = false)
public class CronJobRegistry implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(CronJobRegistry.class);

    private final ObjectProvider<CronJob> jobs;
    private final RedisJobLock lock;

    /**
     * Creates the registry.
     *
     * @param jobs every {@code CronJob} bean, looked up when scheduling starts
     * @param lock the Redis lock every run takes
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code jobs} or {@code lock} is null
     */
    public CronJobRegistry(@NotNull ObjectProvider<CronJob> jobs, @NotNull RedisJobLock lock) {
        Guards.requireNonNull(jobs, FIELD_JOBS);
        Guards.requireNonNull(lock, FIELD_JOB_LOCK);
        this.jobs = jobs;
        this.lock = lock;
    }

    /**
     * Checks every {@code CronJob} bean, then registers each on its cron expression and zone. Nothing is scheduled
     * when any job is invalid.
     *
     * @param registrar Spring's registrar of scheduled tasks
     * @throws IllegalStateException when a job's name, cron expression or lock settings are invalid, or two jobs
     *                               share a name
     */
    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        List<CronJob> all = jobs.orderedStream().toList();
        all.forEach(CronJobRegistry::requireValid);
        requireUniqueNames(all);
        all.forEach(job -> register(registrar, job));
    }

    /**
     * Checks one job: its name first, since every other message names the job, then its cron expression and lock.
     *
     * @param job the job
     * @throws IllegalStateException when the name, cron expression or lock settings are invalid
     */
    private static void requireValid(CronJob job) {
        requireValidName(job);
        requireValidCron(job);
        requireValidLock(job);
    }

    /**
     * Checks the job's name is upper-case SNAKE_CASE, e.g. {@code RETENTION}.
     *
     * @param job the job
     * @throws IllegalStateException when the name is null or not upper-case SNAKE_CASE
     */
    private static void requireValidName(CronJob job) {
        String name = job.name();
        if (!JOB_NAME_PATTERN.matcher(name).matches()) {
            throw new IllegalStateException(String.format(MSG_JOB_INVALID_NAME, name));
        }
    }

    /**
     * Checks the job's cron expression with the scheduler's own parser. Covers jobs whose expression doesn't come
     * from a {@code @ValidCron} setting, e.g. a constant.
     *
     * @param job the job
     * @throws IllegalStateException when the cron expression is invalid
     */
    private static void requireValidCron(CronJob job) {
        if (!CronExpression.isValidExpression(job.cron())) {
            throw new IllegalStateException(String.format(MSG_JOB_INVALID_CRON, job.name(), job.cron()));
        }
    }

    /**
     * Checks the job's lock settings: a key, a TTL of at least {@code MIN_JOB_LOCK_TTL}, between
     * {@code MIN_JOB_LOCK_ATTEMPTS} and {@code MAX_JOB_LOCK_ATTEMPTS} attempts, a retry delay between zero and
     * {@code MAX_JOB_LOCK_RETRY_DELAY}, and a multiplier of at least {@code MIN_JOB_LOCK_RETRY_MULTIPLIER}.
     *
     * @param job the job
     * @throws IllegalStateException when a lock setting is missing or out of range
     */
    private static void requireValidLock(CronJob job) {
        if (StringUtils.isBlank(job.lockKey())) {
            throw new IllegalStateException(String.format(MSG_JOB_BLANK_LOCK_KEY, job.name()));
        }
        Duration ttl = job.lockTtl();
        if (ttl.compareTo(MIN_JOB_LOCK_TTL) < 0) {
            throw new IllegalStateException(
                    String.format(MSG_JOB_INVALID_LOCK_TTL, job.name(), ttl, MIN_JOB_LOCK_TTL_SECONDS));
        }
        int attempts = job.lockAttempts();
        if (attempts < MIN_JOB_LOCK_ATTEMPTS || attempts > MAX_JOB_LOCK_ATTEMPTS) {
            throw new IllegalStateException(String.format(MSG_JOB_INVALID_LOCK_ATTEMPTS, job.name(), attempts,
                    MIN_JOB_LOCK_ATTEMPTS, MAX_JOB_LOCK_ATTEMPTS));
        }
        Duration delay = job.lockRetryDelay();
        if (delay.isNegative() || delay.compareTo(MAX_JOB_LOCK_RETRY_DELAY) > 0) {
            throw new IllegalStateException(String.format(MSG_JOB_INVALID_LOCK_RETRY_DELAY, job.name(), delay,
                    MAX_JOB_LOCK_RETRY_DELAY));
        }
        double multiplier = job.lockRetryMultiplier();
        if (Double.isNaN(multiplier) || multiplier < MIN_JOB_LOCK_RETRY_MULTIPLIER) {
            throw new IllegalStateException(String.format(MSG_JOB_INVALID_LOCK_RETRY_MULTIPLIER, job.name(),
                    multiplier, MIN_JOB_LOCK_RETRY_MULTIPLIER));
        }
    }

    /**
     * Checks no two jobs share a name, so no two share a lock or are confused in the logs.
     *
     * @param all every job
     * @throws IllegalStateException naming the first name used twice
     */
    private static void requireUniqueNames(List<CronJob> all) {
        Set<String> names = new HashSet<>();
        for (CronJob job : all) {
            if (!names.add(job.name())) {
                throw new IllegalStateException(String.format(MSG_JOB_DUPLICATE_NAME, job.name()));
            }
        }
    }

    /**
     * Registers one checked job, every run going through its lock.
     *
     * @param registrar Spring's registrar of scheduled tasks
     * @param job       the job
     */
    private void register(ScheduledTaskRegistrar registrar, CronJob job) {
        CronTrigger trigger = new CronTrigger(job.cron(), job.zone());
        registrar.addCronTask(new CronTask(new LockedJobRun(job, lock), trigger));
        log.atInfo().setMessage("Scheduled job {} at '{}' {} with lock {}")
                .addArgument(job::name).addArgument(job::cron).addArgument(job::zone).addArgument(job::lockKey)
                .log();
    }
}
