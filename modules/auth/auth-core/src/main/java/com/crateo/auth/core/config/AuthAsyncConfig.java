package com.crateo.auth.core.config;

import static com.crateo.auth.core.constant.EmailVerificationConstants.AUTH_RESEND_EXECUTOR;
import static com.crateo.auth.core.constant.EmailVerificationConstants.RESEND_EXECUTOR_THREAD_PREFIX;
import static com.crateo.auth.core.constant.SignUpConstants.AUTH_SIGN_UP_EXECUTOR;
import static com.crateo.auth.core.constant.SignUpConstants.SIGN_UP_EXECUTOR_THREAD_PREFIX;
import static com.crateo.auth.core.constant.SignUpConstants.SIGN_UP_RECOVERY_JOB_NAME;

import java.util.concurrent.RejectedExecutionHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Turns on {@code @Async} and creates AuthModule's two bounded pools: one runs each sign-up's saga after commit
 * ({@code SignUpOpenedListener}), the other sends new verification links ({@code VerificationEmailSender}). They are
 * apart so a burst of resends never delays a sign-up. {@code @EnableAsync} is application-wide and repeating it is
 * harmless; it is here too so the auth module doesn't rely on another module's configuration. Every {@code @Async}
 * method names its executor.
 */
@Configuration(proxyBeanMethods = false)
@EnableAsync
public class AuthAsyncConfig {

    private static final Logger log = LoggerFactory.getLogger(AuthAsyncConfig.class);

    /**
     * Creates the sign-up pool from {@code crateo.auth.sign-up-saga.executor}. When every thread is busy and the queue
     * is full, the saga is not run: the rejection is logged and the sign-up stays due for the recovery job. Rejecting
     * quietly matters: an exception here would reach the caller after its transaction had committed, and running the
     * saga on the caller's thread would run it inside the caller's {@code TenantContext} scope. On shutdown it waits
     * up to {@code awaitTermination} for queued sagas; the recovery job runs any left over.
     *
     * @param properties the auth settings
     * @return the pool, started by Spring
     */
    @Bean(name = AUTH_SIGN_UP_EXECUTOR)
    ThreadPoolTaskExecutor authSignUpExecutor(AuthProperties properties) {
        return boundedPool(SIGN_UP_EXECUTOR_THREAD_PREFIX, properties.signUpSaga().executor(), (task, pool) ->
                log.warn("Sign-up pool is full; a sign-up waits for the {} job", SIGN_UP_RECOVERY_JOB_NAME));
    }

    /**
     * Creates the resend pool from {@code crateo.auth.email-verification.executor}. When every thread is busy and the
     * queue is full, the link is not sent: the rejection is logged, and the user can ask again once the cooldown ends.
     * It rejects quietly for the same reasons as {@code authSignUpExecutor}: running the send on the caller's thread
     * would make the request's timing tell whether an account exists.
     *
     * @param properties the auth settings
     * @return the pool, started by Spring
     */
    @Bean(name = AUTH_RESEND_EXECUTOR)
    ThreadPoolTaskExecutor authResendExecutor(AuthProperties properties) {
        return boundedPool(RESEND_EXECUTOR_THREAD_PREFIX, properties.emailVerification().executor(), (task, pool) ->
                log.warn("Resend pool is full; dropped a verification link, the user can ask again"));
    }

    /**
     * Builds a pool sized by {@code settings}, its threads named after {@code threadPrefix}, that hands a task it
     * cannot take to {@code rejectionHandler} and waits for queued tasks on shutdown.
     *
     * @param threadPrefix     the thread name prefix
     * @param settings         the pool's sizes and shutdown wait
     * @param rejectionHandler what to do with a task the pool cannot take
     * @return the pool, not yet started
     */
    private static ThreadPoolTaskExecutor boundedPool(
            String threadPrefix,
            AuthProperties.Executor settings,
            RejectedExecutionHandler rejectionHandler
    ) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(settings.corePoolSize());
        executor.setMaxPoolSize(settings.maxPoolSize());
        executor.setQueueCapacity(settings.queueCapacity());
        executor.setThreadNamePrefix(threadPrefix);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationMillis(settings.awaitTermination().toMillis());
        executor.setRejectedExecutionHandler(rejectionHandler);
        return executor;
    }
}
