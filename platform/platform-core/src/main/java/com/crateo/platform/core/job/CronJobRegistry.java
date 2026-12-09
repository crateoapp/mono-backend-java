package com.crateo.platform.core.job;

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

    private final ObjectProvider<CronJob> cronJobs;
    private final RedisJobLock redisJobLock;

    /**
     * Creates the registry.
     *
     * @param cronJobs     every {@code CronJob} bean, looked up when scheduling starts
     * @param redisJobLock the Redis lock every run takes
     */
    public CronJobRegistry(ObjectProvider<CronJob> cronJobs, RedisJobLock redisJobLock) {
        this.cronJobs = cronJobs;
        this.redisJobLock = redisJobLock;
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
        List<CronJob> all = cronJobs.orderedStream().toList();
        all.forEach(CronJobRegistry::requireValid);
        requireUniqueNames(all);
        all.forEach(cronJob -> register(registrar, cronJob));
    }

    /**
     * Checks one job: its name first, since every other message names the job, then its cron expression and lock.
     *
     * @param cronJob the job
     * @throws IllegalStateException when the name, cron expression or lock settings are invalid
     */
    private static void requireValid(CronJob cronJob) {
        requireValidName(cronJob);
        requireValidCron(cronJob);
        requireValidLock(cronJob);
    }

    /**
     * Checks the job's name is upper-case SNAKE_CASE, e.g. {@code RETENTION}.
     *
     * @param cronJob the job
     * @throws IllegalStateException when the name is null or not upper-case SNAKE_CASE
     */
    private static void requireValidName(CronJob cronJob) {
        String name = cronJob.name();
        if (!JOB_NAME_PATTERN.matcher(name).matches()) {
            throw new IllegalStateException(String.format(MSG_JOB_INVALID_NAME, name));
        }
    }

    /**
     * Checks the job's cron expression with the scheduler's own parser. Covers jobs whose expression doesn't come
     * from a {@code @ValidCron} setting, e.g. a constant.
     *
     * @param cronJob the job
     * @throws IllegalStateException when the cron expression is invalid
     */
    private static void requireValidCron(CronJob cronJob) {
        if (!CronExpression.isValidExpression(cronJob.cron())) {
            throw new IllegalStateException(String.format(MSG_JOB_INVALID_CRON, cronJob.name(), cronJob.cron()));
        }
    }

    /**
     * Checks the job's lock settings: a key, a TTL of at least {@code MIN_JOB_LOCK_TTL}, between
     * {@code MIN_JOB_LOCK_ATTEMPTS} and {@code MAX_JOB_LOCK_ATTEMPTS} attempts, a retry delay between zero and
     * {@code MAX_JOB_LOCK_RETRY_DELAY}, and a multiplier of at least {@code MIN_JOB_LOCK_RETRY_MULTIPLIER}.
     *
     * @param cronJob the job
     * @throws IllegalStateException when a lock setting is missing or out of range
     */
    private static void requireValidLock(CronJob cronJob) {
        if (StringUtils.isBlank(cronJob.lockKey())) {
            throw new IllegalStateException(String.format(MSG_JOB_BLANK_LOCK_KEY, cronJob.name()));
        }
        Duration ttl = cronJob.lockTtl();
        if (ttl.compareTo(MIN_JOB_LOCK_TTL) < 0) {
            throw new IllegalStateException(
                    String.format(MSG_JOB_INVALID_LOCK_TTL, cronJob.name(), ttl, MIN_JOB_LOCK_TTL_SECONDS));
        }
        int attempts = cronJob.lockAttempts();
        if (attempts < MIN_JOB_LOCK_ATTEMPTS || attempts > MAX_JOB_LOCK_ATTEMPTS) {
            throw new IllegalStateException(String.format(MSG_JOB_INVALID_LOCK_ATTEMPTS, cronJob.name(), attempts,
                    MIN_JOB_LOCK_ATTEMPTS, MAX_JOB_LOCK_ATTEMPTS));
        }
        Duration delay = cronJob.lockRetryDelay();
        if (delay.isNegative() || delay.compareTo(MAX_JOB_LOCK_RETRY_DELAY) > 0) {
            throw new IllegalStateException(String.format(MSG_JOB_INVALID_LOCK_RETRY_DELAY, cronJob.name(), delay,
                    MAX_JOB_LOCK_RETRY_DELAY));
        }
        double multiplier = cronJob.lockRetryMultiplier();
        if (Double.isNaN(multiplier) || multiplier < MIN_JOB_LOCK_RETRY_MULTIPLIER) {
            throw new IllegalStateException(String.format(MSG_JOB_INVALID_LOCK_RETRY_MULTIPLIER, cronJob.name(),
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
        for (CronJob cronJob : all) {
            if (!names.add(cronJob.name())) {
                throw new IllegalStateException(String.format(MSG_JOB_DUPLICATE_NAME, cronJob.name()));
            }
        }
    }

    /**
     * Registers one checked job, every run going through its lock.
     *
     * @param registrar Spring's registrar of scheduled tasks
     * @param cronJob   the job
     */
    private void register(ScheduledTaskRegistrar registrar, CronJob cronJob) {
        CronTrigger trigger = new CronTrigger(cronJob.cron(), cronJob.zone());
        registrar.addCronTask(new CronTask(new LockedJobRun(cronJob, redisJobLock), trigger));
        log.atInfo().setMessage("Scheduled job {} at '{}' {} with lock {}")
                .addArgument(cronJob::name).addArgument(cronJob::cron).addArgument(cronJob::zone)
                .addArgument(cronJob::lockKey)
                .log();
    }
}
