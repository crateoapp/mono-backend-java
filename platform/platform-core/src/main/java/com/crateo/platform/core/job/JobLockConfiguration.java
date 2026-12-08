package com.crateo.platform.core.job;

import jakarta.validation.constraints.NotNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Provides the Redis lock {@code CronJobRegistry} takes before each run. Kept apart from the registry so the registry
 * receives the lock through its constructor instead of building it.
 */
@Configuration(proxyBeanMethods = false)
public class JobLockConfiguration {

    /**
     * Creates the lock on Boot's {@code StringRedisTemplate}.
     *
     * @param redis the Redis client
     * @return the lock
     */
    @Bean
    RedisJobLock redisJobLock(@NotNull StringRedisTemplate redis) {
        return new RedisJobLock(redis);
    }
}
