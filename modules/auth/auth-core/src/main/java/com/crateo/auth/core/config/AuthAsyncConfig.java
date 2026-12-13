package com.crateo.auth.core.config;

import static com.crateo.auth.core.constant.AuthConstants.AUTH_ENTITY_MANAGER_FACTORY;
import static com.crateo.auth.core.constant.security.AuditConstants.AUDIT_EXECUTOR_THREAD_PREFIX;
import static com.crateo.auth.core.constant.security.AuditConstants.AUTH_AUDIT_EXECUTOR;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.AUTH_RESEND_EXECUTOR;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.RESEND_EXECUTOR_THREAD_PREFIX;
import static com.crateo.auth.core.constant.signup.SignUpConstants.AUTH_SIGN_UP_EXECUTOR;
import static com.crateo.auth.core.constant.signup.SignUpConstants.SIGN_UP_EXECUTOR_THREAD_PREFIX;
import static com.crateo.auth.core.constant.signup.SignUpConstants.SIGN_UP_RECOVERY_JOB_NAME;

import java.util.concurrent.RejectedExecutionHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Turns on {@code @Async} and creates AuthModule's bounded pools for sign-up sagas, verification links and audit
 * entries, kept apart so a burst on one never delays the others.
 */
@Configuration(proxyBeanMethods = false)
@EnableAsync
public class AuthAsyncConfig {

    private static final Logger log = LoggerFactory.getLogger(AuthAsyncConfig.class);

    /**
     * Creates the sign-up pool. When full, it logs and drops the saga, which the recovery job runs later.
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
     * Creates the resend pool. When full, it logs and drops the link; sending it on the caller's thread would let the
     * response time tell whether an account exists.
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
     * Creates the audit pool. When full or shut down, it writes the entry on the caller's thread, so none is dropped;
     * it drains before the auth {@code EntityManagerFactory} closes.
     *
     * @param properties the auth settings
     * @return the pool, started by Spring
     */
    @Bean(name = AUTH_AUDIT_EXECUTOR)
    @DependsOn(AUTH_ENTITY_MANAGER_FACTORY)
    ThreadPoolTaskExecutor authAuditExecutor(AuthProperties properties) {
        return boundedPool(AUDIT_EXECUTOR_THREAD_PREFIX, properties.audit().executor(), (task, pool) -> task.run());
    }

    /**
     * Builds a pool sized by {@code settings} that waits for queued tasks on shutdown.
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
