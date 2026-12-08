package com.crateo.auth.core.component;

import static com.crateo.auth.core.constant.RateLimitConstants.FIELD_CLIENT;
import static com.crateo.auth.core.constant.RateLimitConstants.FIELD_PROPERTIES;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.platform.contracts.Guards;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.distributed.BucketProxy;
import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.github.bucket4j.redis.lettuce.Bucket4jLettuce;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.codec.ByteArrayCodec;
import io.lettuce.core.codec.RedisCodec;
import io.lettuce.core.codec.StringCodec;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;

/**
 * Bucket4j token buckets kept in Redis, shared by every instance. Connects on first use, not at startup, so a Redis
 * outage at startup never stops the app; a failed connect is retried on the next call, and once connected Lettuce
 * reconnects by itself. Each key expires as soon as its bucket would be full again, so idle keys don't pile up.
 *
 * <p>Calls fail with Lettuce's {@code RedisException} or Bucket4j's {@code BucketExecutionException} when Redis is
 * down or slow; {@code RateLimitService} lets the request through when that happens.
 */
@Component
public class RateLimitBuckets implements DisposableBean {

    private static final RedisCodec<String, byte[]> CODEC = RedisCodec.of(StringCodec.UTF8, ByteArrayCodec.INSTANCE);

    private final RedisClient client;
    private final Duration timeout;
    private final ReentrantLock connecting = new ReentrantLock();
    private final AtomicReference<@Nullable Connection> connection = new AtomicReference<>();

    /**
     * Creates the buckets over {@code client}, without connecting.
     *
     * @param client     the rate-limit Redis client
     * @param properties the auth settings, for the per-call timeout
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public RateLimitBuckets(@NotNull RedisClient client, @NotNull AuthProperties properties) {
        Guards.requireNonNull(client, FIELD_CLIENT);
        Guards.requireNonNull(properties, FIELD_PROPERTIES);
        this.client = client;
        this.timeout = properties.rateLimit().redisTimeout();
    }

    /**
     * Returns the bucket stored at {@code key}, created from {@code configuration} when Redis holds none.
     *
     * @param key           the Redis key
     * @param configuration the bucket's limits
     * @return a proxy whose every call is one Redis round trip
     * @throws io.lettuce.core.RedisException when Redis can't be reached
     */
    public BucketProxy bucket(@NotBlank String key, @NotNull BucketConfiguration configuration) {
        return proxies().builder().build(key, () -> configuration);
    }

    /**
     * Deletes the bucket stored at {@code key}, so it starts full next time.
     *
     * @param key the Redis key
     * @throws io.lettuce.core.RedisException when Redis can't be reached
     */
    public void remove(@NotBlank String key) {
        proxies().removeProxy(key);
    }

    /**
     * Closes the connection, if one was opened, and forgets it. Holds the connect lock, so a connection being opened
     * at the same moment is either closed here or never stored. The client itself is shut down by its bean.
     */
    @Override
    public void destroy() {
        connecting.lock();
        try {
            Optional.ofNullable(connection.getAndSet(null)).ifPresent(current -> current.redis().close());
        } finally {
            connecting.unlock();
        }
    }

    /**
     * Returns the proxy manager, connecting first if no connection is open yet.
     *
     * @return the proxy manager
     * @throws io.lettuce.core.RedisException when Redis can't be reached
     */
    private ProxyManager<String> proxies() {
        Connection current = connection.get();
        return Objects.nonNull(current) ? current.proxies() : connect().proxies();
    }

    /**
     * Opens the connection once, even when several requests arrive together. A {@code ReentrantLock} rather than
     * {@code synchronized}, so a virtual thread waiting here doesn't pin its carrier thread.
     *
     * @return the open connection and its proxy manager
     * @throws io.lettuce.core.RedisException when Redis can't be reached; the next call tries again
     */
    private Connection connect() {
        connecting.lock();
        try {
            Connection current = connection.get();
            if (Objects.isNull(current)) {
                current = open();
                connection.set(current);
            }
            return current;
        } finally {
            connecting.unlock();
        }
    }

    /**
     * Connects to Redis and builds Bucket4j's compare-and-swap proxy manager on that connection.
     *
     * @return the connection and its proxy manager
     * @throws io.lettuce.core.RedisException when Redis can't be reached
     */
    private Connection open() {
        StatefulRedisConnection<String, byte[]> redis = client.connect(CODEC);
        ProxyManager<String> proxies = Bucket4jLettuce.casBasedBuilder(redis)
                .expirationAfterWrite(ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(Duration.ZERO))
                .requestTimeout(timeout)
                .build();
        return new Connection(redis, proxies);
    }

    /**
     * An open Redis connection and the Bucket4j proxy manager built on it.
     *
     * @param redis   the connection
     * @param proxies the proxy manager
     */
    private record Connection(StatefulRedisConnection<String, byte[]> redis, ProxyManager<String> proxies) {
    }
}
