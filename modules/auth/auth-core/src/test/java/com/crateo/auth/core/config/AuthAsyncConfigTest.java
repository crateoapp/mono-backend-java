package com.crateo.auth.core.config;

import static com.crateo.auth.core.AuthTestFixtures.boundProperties;
import static com.crateo.auth.core.constant.SignUpConstants.DEFAULT_SIGN_UP_EXECUTOR_CORE_POOL_SIZE;
import static com.crateo.auth.core.constant.SignUpConstants.DEFAULT_SIGN_UP_EXECUTOR_MAX_POOL_SIZE;
import static com.crateo.auth.core.constant.SignUpConstants.DEFAULT_SIGN_UP_EXECUTOR_QUEUE_CAPACITY;
import static com.crateo.auth.core.constant.SignUpConstants.SIGN_UP_EXECUTOR_THREAD_PREFIX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Unit tests for the sign-up executor {@code AuthAsyncConfig} builds: its sizes come from the settings, and a task it
 * cannot take is dropped quietly, for {@code SignUpRecoveryJob} to run, instead of throwing at the caller.
 */
class AuthAsyncConfigTest {

    private static final Map<String, String> ONE_THREAD_ONE_SLOT = Map.of(
            "sign-up-saga.executor.core-pool-size", "1",
            "sign-up-saga.executor.max-pool-size", "1",
            "sign-up-saga.executor.queue-capacity", "1");
    private static final long WAIT_SECONDS = 5L;

    private final AuthAsyncConfig authAsyncConfig = new AuthAsyncConfig();

    /**
     * Verifies the pool takes its default sizes and its thread names from the settings.
     */
    @Test
    void sizedFromSettings() {
        ThreadPoolTaskExecutor executor = authAsyncConfig.authSignUpExecutor(boundProperties(Map.of()));

        assertThat(executor.getCorePoolSize()).isEqualTo(Integer.parseInt(DEFAULT_SIGN_UP_EXECUTOR_CORE_POOL_SIZE));
        assertThat(executor.getMaxPoolSize()).isEqualTo(Integer.parseInt(DEFAULT_SIGN_UP_EXECUTOR_MAX_POOL_SIZE));
        assertThat(executor.getQueueCapacity()).isEqualTo(Integer.parseInt(DEFAULT_SIGN_UP_EXECUTOR_QUEUE_CAPACITY));
        assertThat(executor.getThreadNamePrefix()).isEqualTo(SIGN_UP_EXECUTOR_THREAD_PREFIX);
    }

    /**
     * Verifies a task submitted while the only thread is busy and the only queue slot is taken is dropped without an
     * exception and never runs.
     *
     * @throws InterruptedException if the test is interrupted while waiting
     */
    @Test
    void dropsTaskQuietlyWhenFull() throws InterruptedException {
        ThreadPoolTaskExecutor executor = authAsyncConfig.authSignUpExecutor(boundProperties(ONE_THREAD_ONE_SLOT));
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
