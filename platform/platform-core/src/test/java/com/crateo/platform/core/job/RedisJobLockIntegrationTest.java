package com.crateo.platform.core.job;

import static com.crateo.platform.core.CoreTestConstants.INTEGRATION;
import static com.crateo.platform.core.job.TestJob.TTL;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Proves {@code RedisJobLock} on a real Redis: one holder at a time, the TTL is set, and only the holder's token
 * releases the lock, so a run whose lock expired can't free the next holder's.
 */
@Tag(INTEGRATION)
@Testcontainers
class RedisJobLockIntegrationTest {

    private static final String REDIS_IMAGE = "redis:7.4-alpine";
    private static final int REDIS_PORT = 6379;
    private static final String KEY = "crateo:platform:job:TEST_JOB";
    private static final String OTHER_TOKEN = "someone-else";

    @Container
    private static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse(REDIS_IMAGE)).withExposedPorts(REDIS_PORT);

    private static LettuceConnectionFactory connections;
    private static StringRedisTemplate redis;
    private static RedisJobLock redisJobLock;

    /**
     * Connects to the container and builds the lock.
     */
    @BeforeAll
    static void setUp() {
        connections = new LettuceConnectionFactory(
                new RedisStandaloneConfiguration(REDIS.getHost(), REDIS.getMappedPort(REDIS_PORT)));
        connections.afterPropertiesSet();
        connections.start();
        redis = new StringRedisTemplate(connections);
        redisJobLock = new RedisJobLock(redis);
    }

    /**
     * Closes the connection.
     */
    @AfterAll
    static void tearDown() {
        connections.destroy();
    }

    /**
     * Removes the lock key, so each test starts unlocked.
     */
    @AfterEach
    void unlock() {
        redis.delete(KEY);
    }

    /**
     * Verifies a held lock can't be taken again until it is released.
     */
    @Test
    void onlyOneHolderAtATime() {
        String token = redisJobLock.tryAcquire(KEY, TTL).orElseThrow();

        assertThat(redisJobLock.tryAcquire(KEY, TTL)).isEmpty();
        assertThat(redisJobLock.release(KEY, token)).isTrue();
        assertThat(redisJobLock.tryAcquire(KEY, TTL)).isPresent();
    }

    /**
     * Verifies the key holds the token and expires within the TTL.
     */
    @Test
    void lockHasTokenAndTtl() {
        String token = redisJobLock.tryAcquire(KEY, TTL).orElseThrow();

        assertThat(redis.opsForValue().get(KEY)).isEqualTo(token);
        assertThat(redis.getExpire(KEY, TimeUnit.MILLISECONDS)).isPositive().isLessThanOrEqualTo(TTL.toMillis());
    }

    /**
     * Verifies a wrong token doesn't release the lock.
     */
    @Test
    void wrongTokenDoesNotRelease() {
        String token = redisJobLock.tryAcquire(KEY, TTL).orElseThrow();

        assertThat(redisJobLock.release(KEY, OTHER_TOKEN)).isFalse();
        assertThat(redis.opsForValue().get(KEY)).isEqualTo(token);
    }

    /**
     * Verifies releasing an expired lock, now taken by another holder, leaves the new holder's lock alone.
     */
    @Test
    void expiredHolderDoesNotFreeNextHoldersLock() {
        String expired = redisJobLock.tryAcquire(KEY, TTL).orElseThrow();
        redis.delete(KEY);
        String next = redisJobLock.tryAcquire(KEY, TTL).orElseThrow();

        assertThat(redisJobLock.release(KEY, expired)).isFalse();
        assertThat(redis.opsForValue().get(KEY)).isEqualTo(next);
    }

    /**
     * Verifies releasing a lock that is gone is a no-op.
     */
    @Test
    void releasingMissingLockReturnsFalse() {
        String token = redisJobLock.tryAcquire(KEY, TTL).orElseThrow();
        redis.delete(KEY);

        assertThat(redisJobLock.release(KEY, token)).isFalse();
    }
}
