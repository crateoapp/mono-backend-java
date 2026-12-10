package com.crateo.auth.core.component;

import static com.crateo.auth.core.AuthTestFixtures.INTEGRATION;
import static com.crateo.auth.core.constant.RateLimitConstants.ONE_TOKEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.platform.contracts.id.Ids;
import io.github.bucket4j.BucketConfiguration;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Runs {@code RateLimitBuckets} against a real Redis: Bucket4j's compare-and-swap buckets over Lettuce share their
 * count across instances, {@code remove} resets a bucket, and the lazily opened connection is reopened after
 * {@code destroy}.
 *
 * <p>Every test uses fresh keys, so the tests never see each other's buckets.
 */
@Tag(INTEGRATION)
@Testcontainers
class RateLimitBucketsIntegrationTest {

    private static final String REDIS_IMAGE = "redis:7.4-alpine";
    private static final int REDIS_PORT = 6379;
    private static final int CAPACITY = 2;
    private static final Duration REFILL_PERIOD = Duration.ofHours(1);
    private static final Duration REDIS_TIMEOUT = Duration.ofSeconds(2);
    private static final String KEY_FORMAT = "crateo:auth:rl:test:%s";
    private static final BucketConfiguration LIMIT = BucketConfiguration.builder()
            .addLimit(limit -> limit.capacity(CAPACITY).refillGreedy(CAPACITY, REFILL_PERIOD))
            .build();

    @Container
    private static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse(REDIS_IMAGE)).withExposedPorts(REDIS_PORT);

    private static RedisClient client;

    private final RateLimitBuckets rateLimitBuckets = new RateLimitBuckets(client, properties());
    private final RateLimitBuckets otherInstanceRateLimitBuckets = new RateLimitBuckets(client, properties());
    private final String key = String.format(KEY_FORMAT, Ids.newId());

    /**
     * Creates the Lettuce client for the container; it connects only when a bucket is first used.
     */
    @BeforeAll
    static void createClient() {
        client = RedisClient.create(RedisURI.create(REDIS.getHost(), REDIS.getMappedPort(REDIS_PORT)));
    }

    /**
     * Shuts the client down.
     */
    @AfterAll
    static void shutdownClient() {
        client.shutdown();
    }

    /**
     * Closes both instances' connections.
     */
    @AfterEach
    void closeConnections() {
        rateLimitBuckets.destroy();
        otherInstanceRateLimitBuckets.destroy();
    }

    /**
     * Verifies a bucket allows {@code CAPACITY} tokens and then refuses, counting across two instances.
     */
    @Test
    void bucketIsSharedAcrossInstances() {
        assertThat(rateLimitBuckets.bucket(key, LIMIT).tryConsume(ONE_TOKEN)).isTrue();
        assertThat(otherInstanceRateLimitBuckets.bucket(key, LIMIT).tryConsume(ONE_TOKEN)).isTrue();

        assertThat(rateLimitBuckets.bucket(key, LIMIT).tryConsume(ONE_TOKEN)).isFalse();
        assertThat(otherInstanceRateLimitBuckets.bucket(key, LIMIT).tryConsume(ONE_TOKEN)).isFalse();
    }

    /**
     * Verifies {@code remove} deletes the bucket, so the next use starts full.
     */
    @Test
    void removeResetsBucket() {
        rateLimitBuckets.bucket(key, LIMIT).tryConsume(CAPACITY);

        rateLimitBuckets.remove(key);

        assertThat(rateLimitBuckets.bucket(key, LIMIT).getAvailableTokens()).isEqualTo(CAPACITY);
    }

    /**
     * Verifies the connection is reopened after {@code destroy}, with the bucket's state kept in Redis.
     */
    @Test
    void reconnectsAfterDestroy() {
        rateLimitBuckets.bucket(key, LIMIT).tryConsume(ONE_TOKEN);

        rateLimitBuckets.destroy();
        rateLimitBuckets.destroy();

        assertThat(rateLimitBuckets.bucket(key, LIMIT).getAvailableTokens()).isEqualTo(CAPACITY - ONE_TOKEN);
    }

    /**
     * Returns auth settings carrying only the rate-limit group.
     *
     * @return the settings
     */
    private static AuthProperties properties() {
        AuthProperties properties = mock(AuthProperties.class);
        when(properties.rateLimit()).thenReturn(
                new AuthProperties.RateLimit(CAPACITY, REFILL_PERIOD, CAPACITY, REFILL_PERIOD, REDIS_TIMEOUT));
        return properties;
    }
}
