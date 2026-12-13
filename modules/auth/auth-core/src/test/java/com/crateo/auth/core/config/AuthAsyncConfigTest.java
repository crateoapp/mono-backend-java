package com.crateo.auth.core.config;

import static com.crateo.auth.core.AuthTestFixtures.boundProperties;
import static com.crateo.auth.core.constant.security.AuditConstants.AUDIT_EXECUTOR_THREAD_PREFIX;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.RESEND_EXECUTOR_THREAD_PREFIX;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_EXECUTOR_CORE_POOL_SIZE;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_EXECUTOR_MAX_POOL_SIZE;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_EXECUTOR_QUEUE_CAPACITY;
import static com.crateo.auth.core.constant.signup.SignUpConstants.SIGN_UP_EXECUTOR_THREAD_PREFIX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Unit tests for the executors {@code AuthAsyncConfig} builds: their sizes come from their own settings; the sign-up
 * and resend pools drop a task they cannot take, and the audit pool runs it on the caller's thread.
 */
class AuthAsyncConfigTest {

    private static final Map<String, String> SIGN_UP_ONE_THREAD_ONE_SLOT = Map.of(
            "sign-up-saga.executor.core-pool-size", "1",
            "sign-up-saga.executor.max-pool-size", "1",
            "sign-up-saga.executor.queue-capacity", "1");
    private static final Map<String, String> RESEND_ONE_THREAD_ONE_SLOT = Map.of(
            "email-verification.executor.core-pool-size", "1",
            "email-verification.executor.max-pool-size", "1",
            "email-verification.executor.queue-capacity", "1");
    private static final Map<String, String> AUDIT_ONE_THREAD_ONE_SLOT = Map.of(
            "audit.executor.core-pool-size", "1",
            "audit.executor.max-pool-size", "1",
            "audit.executor.queue-capacity", "1");
    private static final long WAIT_SECONDS = 5L;

    private final AuthAsyncConfig authAsyncConfig = new AuthAsyncConfig();

    /**
     * Verifies the sign-up pool takes its default sizes and its thread names from the settings.
     */
    @Test
    void signUpPoolSizedFromSettings() {
        assertDefaultSizes(authAsyncConfig.authSignUpExecutor(boundProperties(Map.of())),
                SIGN_UP_EXECUTOR_THREAD_PREFIX);
    }

    /**
     * Verifies the resend pool takes the same default sizes, its own thread names, and its own settings: sizing the
     * sign-up pool leaves it unchanged.
     */
    @Test
    void resendPoolSizedFromItsOwnSettings() {
        assertDefaultSizes(authAsyncConfig.authResendExecutor(boundProperties(SIGN_UP_ONE_THREAD_ONE_SLOT)),
                RESEND_EXECUTOR_THREAD_PREFIX);
    }

    /**
     * Verifies the sign-up pool drops a task quietly when full, for {@code SignUpRecoveryJob} to run.
     *
     * @throws InterruptedException if the test is interrupted while waiting
     */
    @Test
    void signUpPoolDropsTaskQuietlyWhenFull() throws InterruptedException {
        assertDropsQuietlyWhenFull(authAsyncConfig.authSignUpExecutor(boundProperties(SIGN_UP_ONE_THREAD_ONE_SLOT)));
    }

    /**
     * Verifies the resend pool drops a link quietly when full; the user can ask again.
     *
     * @throws InterruptedException if the test is interrupted while waiting
     */
    @Test
    void resendPoolDropsTaskQuietlyWhenFull() throws InterruptedException {
        assertDropsQuietlyWhenFull(authAsyncConfig.authResendExecutor(boundProperties(RESEND_ONE_THREAD_ONE_SLOT)));
    }

    /**
     * Verifies the audit pool takes the default sizes, its own thread names, and its own settings.
     */
    @Test
    void auditPoolSizedFromItsOwnSettings() {
        assertDefaultSizes(authAsyncConfig.authAuditExecutor(boundProperties(RESEND_ONE_THREAD_ONE_SLOT)),
                AUDIT_EXECUTOR_THREAD_PREFIX);
    }

    /**
     * Verifies the audit pool runs a task it cannot queue on the caller's thread instead of dropping it.
     *
     * @throws InterruptedException if the test is interrupted while waiting
     */
    @Test
    void auditPoolRunsTaskOnCallerWhenFull() throws InterruptedException {
        ThreadPoolTaskExecutor executor = authAsyncConfig.authAuditExecutor(boundProperties(AUDIT_ONE_THREAD_ONE_SLOT));
        executor.initialize();
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicReference<Thread> ranOn = new AtomicReference<>();
        try {
            executor.execute(() -> {
                started.countDown();
                awaitQuietly(release);
            });
            assertThat(started.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
            executor.execute(() -> { });

            executor.execute(() -> ranOn.set(Thread.currentThread()));
        } finally {
            release.countDown();
            executor.shutdown();
        }
        assertThat(ranOn).hasValue(Thread.currentThread());
    }

    /**
     * Verifies the audit pool still runs a task, on the caller's thread, once it has shut down.
     */
    @Test
    void auditPoolRunsTaskOnCallerAfterShutdown() {
        ThreadPoolTaskExecutor executor = authAsyncConfig.authAuditExecutor(boundProperties(Map.of()));
        executor.initialize();
        executor.shutdown();
        AtomicReference<Thread> ranOn = new AtomicReference<>();

        executor.execute(() -> ranOn.set(Thread.currentThread()));

        assertThat(ranOn).hasValue(Thread.currentThread());
    }

    /**
     * Asserts {@code executor} has the default sizes and threads named after {@code threadPrefix}.
     *
     * @param executor     the pool
     * @param threadPrefix the expected thread name prefix
     */
    private static void assertDefaultSizes(ThreadPoolTaskExecutor executor, String threadPrefix) {
        assertThat(executor.getCorePoolSize()).isEqualTo(Integer.parseInt(DEFAULT_SIGN_UP_EXECUTOR_CORE_POOL_SIZE));
        assertThat(executor.getMaxPoolSize()).isEqualTo(Integer.parseInt(DEFAULT_SIGN_UP_EXECUTOR_MAX_POOL_SIZE));
        assertThat(executor.getQueueCapacity()).isEqualTo(Integer.parseInt(DEFAULT_SIGN_UP_EXECUTOR_QUEUE_CAPACITY));
        assertThat(executor.getThreadNamePrefix()).isEqualTo(threadPrefix);
    }

    /**
     * Asserts a task submitted to {@code executor}, a one-thread one-slot pool, while its thread is busy and its slot
     * taken is dropped without an exception and never runs.
     *
     * @param executor the pool, not yet started
     * @throws InterruptedException if the test is interrupted while waiting
     */
    private static void assertDropsQuietlyWhenFull(ThreadPoolTaskExecutor executor) throws InterruptedException {
        executor.initialize();
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean droppedRan = new AtomicBoolean();
        try {
            executor.execute(() -> {
                started.countDown();
                awaitQuietly(release);
            });
            assertThat(started.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
            executor.execute(() -> { });

            assertThatCode(() -> executor.execute(() -> droppedRan.set(true))).doesNotThrowAnyException();
        } finally {
            release.countDown();
            executor.shutdown();
        }
        assertThat(droppedRan).isFalse();
    }

    /**
     * Waits for {@code latch}, keeping the thread's interrupt flag if interrupted.
     *
     * @param latch the latch to wait for
     */
    private static void awaitQuietly(CountDownLatch latch) {
        try {
            latch.await(WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
