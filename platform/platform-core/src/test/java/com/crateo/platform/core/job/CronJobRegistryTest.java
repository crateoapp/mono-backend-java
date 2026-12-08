package com.crateo.platform.core.job;

import static com.crateo.platform.core.job.JobConstants.JOB_LOCK_KEY_FORMAT;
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
import static com.crateo.platform.core.job.TestJob.NAME;
import static com.crateo.platform.core.job.TestJob.OTHER_NAME;
import static com.crateo.platform.core.testsupport.TestSupport.expectValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

/**
 * Tests {@code CronJobRegistry}: valid jobs are registered on their cron expressions behind {@code LockedJobRun}, and
 * any bad name, duplicate name, cron expression or lock setting stops startup with the job's name, before anything is
 * scheduled.
 */
class CronJobRegistryTest {

    private static final String BLANK = "   ";
    private static final String INVALID_CRON = "not a cron";
    private static final String OTHER_CRON = "0 30 * * * *";
    private static final String LOWER_CASE_NAME = "test_job";
    private static final String TRAILING_UNDERSCORE_NAME = "TEST_";
    private static final String LEADING_UNDERSCORE_NAME = "_TEST";
    private static final String LEADING_DIGIT_NAME = "1TEST";
    private static final String DOUBLE_UNDERSCORE_NAME = "TEST__JOB";
    private static final String HYPHENATED_NAME = "TEST-JOB";
    private static final String DIGITS_NAME = "JOB_2";
    private static final Duration SHORT_TTL = Duration.ofMillis(999);
    private static final Duration NEGATIVE_DELAY = Duration.ofMillis(-1);
    private static final Duration LONG_DELAY = MAX_JOB_LOCK_RETRY_DELAY.plusMillis(1);
    private static final int TOO_FEW_ATTEMPTS = MIN_JOB_LOCK_ATTEMPTS - 1;
    private static final int TOO_MANY_ATTEMPTS = MAX_JOB_LOCK_ATTEMPTS + 1;
    private static final double SMALL_MULTIPLIER = 0.5;

    private final RedisJobLock lock = mock(RedisJobLock.class);
    private final ScheduledTaskRegistrar registrar = new ScheduledTaskRegistrar();

    /**
     * Verifies the constructor rejects a {@code null} job provider or lock.
     */
    @Test
    void constructorRejectsNullArguments() {
        ObjectProvider<CronJob> jobs = provider();

        expectValidationFailure(() -> new CronJobRegistry(null, lock));
        expectValidationFailure(() -> new CronJobRegistry(jobs, null));
    }

    /**
     * Verifies every valid job is registered on its own cron expression, and each scheduled run first tries that
     * job's lock.
     */
    @Test
    void registersEveryValidJobBehindItsLock() {
        TestJob first = TestJob.valid();
        TestJob second = TestJob.valid().withName(OTHER_NAME).withCron(OTHER_CRON);
        when(lock.tryAcquire(anyString(), any())).thenReturn(Optional.empty());

        configure(first, second);

        List<CronTask> tasks = registrar.getCronTaskList();
        assertThat(tasks).extracting(CronTask::getExpression).containsExactly(first.cron(), second.cron());
        tasks.forEach(task -> task.getRunnable().run());
        verify(lock).tryAcquire(first.lockKey(), first.lockTtl());
        verify(lock).tryAcquire(second.lockKey(), second.lockTtl());
    }

    /**
     * Verifies no jobs means nothing is scheduled and nothing fails.
     */
    @Test
    void registersNothingWithoutJobs() {
        configure();

        assertThat(registrar.getCronTaskList()).isEmpty();
    }

    /**
     * Verifies the lowest and highest allowed lock settings, and a name with digits, are accepted.
     */
    @Test
    void acceptsBoundaryLockSettings() {
        TestJob lowest = TestJob.valid().withTtl(MIN_JOB_LOCK_TTL).withAttempts(MIN_JOB_LOCK_ATTEMPTS)
                .withDelay(Duration.ZERO).withMultiplier(MIN_JOB_LOCK_RETRY_MULTIPLIER);
        TestJob highest = TestJob.valid().withName(DIGITS_NAME).withAttempts(MAX_JOB_LOCK_ATTEMPTS)
                .withDelay(MAX_JOB_LOCK_RETRY_DELAY);

        configure(lowest, highest);

        assertThat(registrar.getCronTaskList()).hasSize(2);
    }

    /**
     * Verifies the default lock key is {@code crateo:platform:job:<name>}.
     */
    @Test
    void defaultLockKeyNamesTheJob() {
        assertThat(TestJob.valid().lockKey()).isEqualTo(String.format(JOB_LOCK_KEY_FORMAT, NAME));
    }

    /**
     * Verifies a name that isn't upper-case SNAKE_CASE stops startup, naming the bad name, and nothing is scheduled.
     *
     * @param name the bad name
     */
    @ParameterizedTest
    @MethodSource("invalidNames")
    void rejectsInvalidName(String name) {
        expectStartupFailure(String.format(MSG_JOB_INVALID_NAME, name), TestJob.valid().withName(name));
    }

    /**
     * Verifies two jobs with one name stop startup, naming it, and neither is scheduled.
     */
    @Test
    void rejectsDuplicateName() {
        expectStartupFailure(String.format(MSG_JOB_DUPLICATE_NAME, NAME), TestJob.valid(),
                TestJob.valid().withCron(OTHER_CRON));
    }

    /**
     * Verifies an invalid cron expression stops startup, naming the job and the expression.
     */
    @Test
    void rejectsInvalidCron() {
        expectStartupFailure(String.format(MSG_JOB_INVALID_CRON, NAME, INVALID_CRON),
                TestJob.valid().withCron(INVALID_CRON));
    }

    /**
     * Verifies a bad job stops startup even after a valid one, so nothing is scheduled at all.
     */
    @Test
    void schedulesNothingWhenALaterJobIsInvalid() {
        expectStartupFailure(String.format(MSG_JOB_INVALID_CRON, OTHER_NAME, INVALID_CRON), TestJob.valid(),
                TestJob.valid().withName(OTHER_NAME).withCron(INVALID_CRON));
    }

    /**
     * Verifies each out-of-range lock setting stops startup with its own message.
     *
     * @param job      the job with the bad setting
     * @param expected the startup error
     */
    @ParameterizedTest
    @MethodSource("invalidLocks")
    void rejectsInvalidLockSettings(TestJob job, String expected) {
        expectStartupFailure(expected, job);
    }

    /**
     * Returns names that aren't upper-case SNAKE_CASE.
     *
     * @return the names
     */
    static Stream<String> invalidNames() {
        return Stream.of(BLANK, LOWER_CASE_NAME, TRAILING_UNDERSCORE_NAME, LEADING_UNDERSCORE_NAME, LEADING_DIGIT_NAME,
                DOUBLE_UNDERSCORE_NAME, HYPHENATED_NAME);
    }

    /**
     * Returns jobs with one bad lock setting each, with the error each must raise.
     *
     * @return the jobs and errors
     */
    static Stream<Arguments> invalidLocks() {
        TestJob job = TestJob.valid();
        return Stream.of(
                Arguments.of(job.withKey(BLANK), String.format(MSG_JOB_BLANK_LOCK_KEY, NAME)),
                Arguments.of(job.withTtl(SHORT_TTL),
                        String.format(MSG_JOB_INVALID_LOCK_TTL, NAME, SHORT_TTL, MIN_JOB_LOCK_TTL_SECONDS)),
                Arguments.of(job.withAttempts(TOO_FEW_ATTEMPTS), String.format(MSG_JOB_INVALID_LOCK_ATTEMPTS, NAME,
                        TOO_FEW_ATTEMPTS, MIN_JOB_LOCK_ATTEMPTS, MAX_JOB_LOCK_ATTEMPTS)),
                Arguments.of(job.withAttempts(TOO_MANY_ATTEMPTS), String.format(MSG_JOB_INVALID_LOCK_ATTEMPTS, NAME,
                        TOO_MANY_ATTEMPTS, MIN_JOB_LOCK_ATTEMPTS, MAX_JOB_LOCK_ATTEMPTS)),
                Arguments.of(job.withDelay(NEGATIVE_DELAY), String.format(MSG_JOB_INVALID_LOCK_RETRY_DELAY, NAME,
                        NEGATIVE_DELAY, MAX_JOB_LOCK_RETRY_DELAY)),
                Arguments.of(job.withDelay(LONG_DELAY), String.format(MSG_JOB_INVALID_LOCK_RETRY_DELAY, NAME,
                        LONG_DELAY, MAX_JOB_LOCK_RETRY_DELAY)),
                Arguments.of(job.withMultiplier(Double.NaN), String.format(MSG_JOB_INVALID_LOCK_RETRY_MULTIPLIER,
                        NAME, Double.NaN, MIN_JOB_LOCK_RETRY_MULTIPLIER)),
                Arguments.of(job.withMultiplier(SMALL_MULTIPLIER), String.format(
                        MSG_JOB_INVALID_LOCK_RETRY_MULTIPLIER, NAME, SMALL_MULTIPLIER, MIN_JOB_LOCK_RETRY_MULTIPLIER)));
    }

    /**
     * Asserts configuring {@code jobs} fails with {@code expected} and schedules nothing.
     *
     * @param expected the startup error
     * @param jobs     the jobs
     */
    private void expectStartupFailure(String expected, CronJob... jobs) {
        assertThatThrownBy(() -> configure(jobs)).isInstanceOf(IllegalStateException.class).hasMessage(expected);
        assertThat(registrar.getCronTaskList()).isEmpty();
    }

    /**
     * Builds the registry over {@code jobs} and configures {@code registrar}.
     *
     * @param jobs the jobs
     */
    private void configure(CronJob... jobs) {
        new CronJobRegistry(provider(jobs), lock).configureTasks(registrar);
    }

    /**
     * Returns a provider that streams {@code jobs} in order.
     *
     * @param jobs the jobs
     * @return the provider
     */
    @SuppressWarnings("unchecked")
    private static ObjectProvider<CronJob> provider(CronJob... jobs) {
        ObjectProvider<CronJob> provider = mock(ObjectProvider.class);
        when(provider.orderedStream()).thenAnswer(invocation -> Stream.of(jobs));
        return provider;
    }
}
