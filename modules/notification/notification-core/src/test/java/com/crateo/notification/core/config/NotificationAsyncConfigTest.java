package com.crateo.notification.core.config;

import static com.crateo.notification.core.NotificationTestFixtures.PROPERTIES;
import static com.crateo.notification.core.NotificationTestFixtures.properties;
import static com.crateo.notification.core.constant.EmailConstants.EMAIL_EXECUTOR_THREAD_PREFIX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Unit tests for the email executor {@code NotificationAsyncConfig} builds: its sizes come from the settings, and a
 * task it cannot take is dropped quietly, for {@code EmailRetryJob} to send, instead of throwing at the caller.
 */
class NotificationAsyncConfigTest {

    private static final int DEFAULT_CORE_POOL_SIZE = 2;
    private static final int DEFAULT_MAX_POOL_SIZE = 4;
    private static final int DEFAULT_QUEUE_CAPACITY = 500;
    private static final Map<String, String> ONE_THREAD_ONE_SLOT = Map.of(
            "email.executor.core-pool-size", "1",
            "email.executor.max-pool-size", "1",
            "email.executor.queue-capacity", "1");
    private static final long WAIT_SECONDS = 5L;

    private final NotificationAsyncConfig notificationAsyncConfig = new NotificationAsyncConfig();

    /**
     * Verifies the pool takes its sizes and thread names from the settings.
     */
    @Test
    void sizedFromSettings() {
        ThreadPoolTaskExecutor executor = notificationAsyncConfig.notificationEmailExecutor(PROPERTIES);

        assertThat(executor.getCorePoolSize()).isEqualTo(DEFAULT_CORE_POOL_SIZE);
        assertThat(executor.getMaxPoolSize()).isEqualTo(DEFAULT_MAX_POOL_SIZE);
        assertThat(executor.getQueueCapacity()).isEqualTo(DEFAULT_QUEUE_CAPACITY);
        assertThat(executor.getThreadNamePrefix()).isEqualTo(EMAIL_EXECUTOR_THREAD_PREFIX);
    }

    /**
     * Verifies a task submitted while the only thread is busy and the only queue slot is taken is dropped without an
     * exception and never runs.
     *
     * @throws InterruptedException if the test is interrupted while waiting
     */
    @Test
    void dropsTaskQuietlyWhenFull() throws InterruptedException {
        ThreadPoolTaskExecutor executor =
                notificationAsyncConfig.notificationEmailExecutor(properties(ONE_THREAD_ONE_SLOT));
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
