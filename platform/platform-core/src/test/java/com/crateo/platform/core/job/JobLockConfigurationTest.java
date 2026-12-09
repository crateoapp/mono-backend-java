package com.crateo.platform.core.job;

import static com.crateo.platform.core.job.TestJob.TTL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import jakarta.validation.ConstraintViolationException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Tests {@code JobLockConfiguration}: it provides the lock on the context's Redis client, and the lock's arguments
 * are checked by method validation before Redis is called.
 */
class JobLockConfigurationTest {

    private static final String KEY = "crateo:platform:job:TEST_JOB";
    private static final String TOKEN = "token";
    private static final String BLANK = "   ";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withBean(StringRedisTemplate.class, () -> mock(StringRedisTemplate.class))
            .withUserConfiguration(JobLockConfiguration.class);

    /**
     * Verifies the context has exactly one {@code RedisJobLock}.
     */
    @Test
    void providesLock() {
        runner.run(context -> assertThat(context).hasSingleBean(RedisJobLock.class));
    }

    /**
     * Verifies the lock is a CGLIB proxy, which {@code @Validated} needs.
     */
    @Test
    void lockIsProxiedForMethodValidation() {
        runner.run(context -> assertThat(AopUtils.isCglibProxy(context.getBean(RedisJobLock.class))).isTrue());
    }

    /**
     * Verifies {@code tryAcquire} rejects a blank key and a {@code null} TTL through method validation.
     */
    @Test
    void tryAcquireArgumentsAreValidated() {
        runner.run(context -> {
            RedisJobLock redisJobLock = context.getBean(RedisJobLock.class);
            assertConstraintViolation(() -> redisJobLock.tryAcquire(BLANK, TTL));
            assertConstraintViolation(() -> redisJobLock.tryAcquire(KEY, null));
        });
    }

    /**
     * Verifies {@code release} rejects a blank key or token through method validation.
     */
    @Test
    void releaseArgumentsAreValidated() {
        runner.run(context -> {
            RedisJobLock redisJobLock = context.getBean(RedisJobLock.class);
            assertConstraintViolation(() -> redisJobLock.release(BLANK, TOKEN));
            assertConstraintViolation(() -> redisJobLock.release(KEY, BLANK));
        });
    }

    /**
     * Asserts {@code call} is rejected by method validation with {@code ConstraintViolationException}.
     *
     * @param call the proxied call
     */
    private static void assertConstraintViolation(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(ConstraintViolationException.class);
    }
}
