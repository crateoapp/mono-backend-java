package com.crateo.notification.core.config;

import static com.crateo.notification.core.constant.EmailConstants.EMAIL_EXECUTOR_THREAD_PREFIX;
import static com.crateo.notification.core.constant.EmailConstants.EMAIL_RETRY_JOB_NAME;
import static com.crateo.notification.core.constant.EmailConstants.NOTIFICATION_EMAIL_EXECUTOR;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Turns on {@code @Async} and creates the bounded pool that sends emails after commit ({@code EmailQueuedListener}).
 * {@code @EnableAsync} is application-wide, but every {@code @Async} method names its executor, so this pool runs
 * emails only. {@code spring.task.execution.mode=force} in {@code application.yml} keeps Spring Boot's own
 * {@code applicationTaskExecutor}, which Boot would otherwise drop once any other executor bean exists.
 */
@Configuration(proxyBeanMethods = false)
@EnableAsync
public class NotificationAsyncConfig {

    private static final Logger log = LoggerFactory.getLogger(NotificationAsyncConfig.class);

    /**
     * Creates the email pool from {@code crateo.notification.email.executor}. When every thread is busy and the queue
     * is full, the email is not sent now: the rejection is logged, and the row stays {@code PENDING} for
     * {@code EmailRetryJob}. Rejecting quietly matters, since an exception here would reach the caller after its
     * transaction had already committed. On shutdown it waits up to {@code awaitTermination} for queued sends; the
     * retry job sends any left over.
     *
     * @param properties the notification settings
     * @return the pool, started by Spring
     */
    @Bean(name = NOTIFICATION_EMAIL_EXECUTOR)
    ThreadPoolTaskExecutor notificationEmailExecutor(NotificationProperties properties) {
        NotificationProperties.Executor settings = properties.email().executor();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(settings.corePoolSize());
        executor.setMaxPoolSize(settings.maxPoolSize());
        executor.setQueueCapacity(settings.queueCapacity());
        executor.setThreadNamePrefix(EMAIL_EXECUTOR_THREAD_PREFIX);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationMillis(settings.awaitTermination().toMillis());
        executor.setRejectedExecutionHandler((task, pool) ->
                log.warn("Email executor is full; the {} job will send the email", EMAIL_RETRY_JOB_NAME));
        return executor;
    }
}
