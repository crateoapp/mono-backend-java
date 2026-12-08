package com.crateo.platform.core.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Tests {@code JobLockConfiguration}: it provides the lock on the context's Redis client.
 */
class JobLockConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withBean(StringRedisTemplate.class, () -> mock(StringRedisTemplate.class))
            .withUserConfiguration(JobLockConfiguration.class);

    /**
     * Verifies the context has exactly one {@code RedisJobLock}.
     */
    @Test
    void providesLock() {
        runner.run(context -> assertThat(context).hasSingleBean(RedisJobLock.class));
    }
}
