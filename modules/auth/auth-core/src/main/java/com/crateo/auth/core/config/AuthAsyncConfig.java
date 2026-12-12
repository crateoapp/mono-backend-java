package com.crateo.auth.core.config;

import static com.crateo.auth.core.constant.SignUpConstants.AUTH_SIGN_UP_EXECUTOR;
import static com.crateo.auth.core.constant.SignUpConstants.SIGN_UP_EXECUTOR_THREAD_PREFIX;
import static com.crateo.auth.core.constant.SignUpConstants.SIGN_UP_RECOVERY_JOB_NAME;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Turns on {@code @Async} and creates the bounded pool that runs each sign-up's saga after commit
 * ({@code SignUpOpenedListener}). {@code @EnableAsync} is application-wide and repeating it is harmless; it is here too
 * so the auth module doesn't rely on another module's configuration. Every {@code @Async} method names its executor,
 * so this pool runs sign-ups only.
 */
@Configuration(proxyBeanMethods = false)
@EnableAsync
public class AuthAsyncConfig {

    private static final Logger log = LoggerFactory.getLogger(AuthAsyncConfig.class);

    /**
     * Creates the sign-up pool from {@code crateo.auth.sign-up-saga.executor}; it also sends new verification links
     * ({@code VerificationEmailSender}). When every thread is busy and the queue is full, the task is not run: the
     * rejection is logged, a sign-up stays due for the recovery job, and a resend is dropped.
     * Rejecting quietly matters: an exception here would reach the caller after its transaction had committed, and
     * running the saga on the caller's thread would run it inside the caller's {@code TenantContext} scope. On shutdown
     * it waits up to {@code awaitTermination} for queued sagas; the recovery job runs any left over.
     *
     * @param properties the auth settings
     * @return the pool, started by Spring
     */
    @Bean(name = AUTH_SIGN_UP_EXECUTOR)
    ThreadPoolTaskExecutor authSignUpExecutor(AuthProperties properties) {
        AuthProperties.Executor settings = properties.signUpSaga().executor();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(settings.corePoolSize());
        executor.setMaxPoolSize(settings.maxPoolSize());
        executor.setQueueCapacity(settings.queueCapacity());
        executor.setThreadNamePrefix(SIGN_UP_EXECUTOR_THREAD_PREFIX);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationMillis(settings.awaitTermination().toMillis());
        executor.setRejectedExecutionHandler((task, pool) -> log.warn(
                "Sign-up pool is full; dropped a task: a sign-up waits for the {} job, a resend for a new request",
                SIGN_UP_RECOVERY_JOB_NAME));
        return executor;
    }
}
