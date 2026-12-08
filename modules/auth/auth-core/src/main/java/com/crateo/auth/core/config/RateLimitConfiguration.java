package com.crateo.auth.core.config;

import static com.crateo.auth.core.constant.RateLimitConstants.MSG_REDIS_TOPOLOGY_UNSUPPORTED;
import static com.crateo.auth.core.constant.RateLimitConstants.MSG_STANDALONE_REDIS_REQUIRED;
import static com.crateo.auth.core.constant.RateLimitConstants.REDIS_CLIENT_SHUTDOWN;

import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.SocketOptions;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.Objects;
import java.util.stream.Stream;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.data.redis.autoconfigure.DataRedisConnectionDetails;
import org.springframework.boot.data.redis.autoconfigure.DataRedisProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The Redis client the sign-in rate limits use. Bucket4j needs a Lettuce connection of its own, so this client is
 * built from the same {@code spring.data.redis} settings Spring Boot uses (host, port, database, credentials, SSL),
 * with {@code crateo.auth.rate-limit.redis-timeout} as both connect and command timeout, so a slow Redis delays a
 * sign-in by at most that much. It connects to the standalone (or primary) endpoint only: startup fails when
 * {@code spring.data.redis} configures Sentinel, Cluster or master/replica nodes, or gives no standalone endpoint.
 */
@Configuration(proxyBeanMethods = false)
public class RateLimitConfiguration {

    private static final Logger log = LoggerFactory.getLogger(RateLimitConfiguration.class);

    /**
     * Creates the client. It opens no connection here: {@code RateLimitBuckets} connects on first use, so a Redis
     * outage at startup never stops the app.
     *
     * @param details    where Redis is, as Spring Boot resolved it
     * @param redis      Spring Boot's Redis settings, for SSL
     * @param properties the auth settings, for the timeout
     * @return the client, shut down with the context
     * @throws IllegalStateException when Redis is not configured as a single standalone (or primary) endpoint
     */
    @Bean(destroyMethod = REDIS_CLIENT_SHUTDOWN)
    RedisClient authRateLimitRedisClient(@NotNull DataRedisConnectionDetails details,
                                         @NotNull DataRedisProperties redis, @NotNull AuthProperties properties) {
        Duration timeout = properties.rateLimit().redisTimeout();
        RedisClient client = RedisClient.create(redisUri(details, redis, timeout));
        client.setOptions(ClientOptions.builder()
                .socketOptions(SocketOptions.builder().connectTimeout(timeout).build())
                .build());
        return client;
    }

    /**
     * Builds the address of the standalone (or primary) Redis endpoint. Refuses a Sentinel, Cluster or master/replica
     * setup first, since Boot would still report a {@code Standalone} node for it (the default {@code localhost:6379})
     * and the rate limits would silently miss the real Redis; then refuses details with no {@code Standalone} node.
     *
     * @param details where Redis is
     * @param redis   Spring Boot's Redis settings
     * @param timeout the command timeout
     * @return the address
     * @throws IllegalStateException when Redis is not configured as a single standalone (or primary) endpoint
     */
    private static RedisURI redisUri(DataRedisConnectionDetails details, DataRedisProperties redis, Duration timeout) {
        requireStandaloneTopology(details);
        DataRedisConnectionDetails.Standalone node = details.getStandalone();
        if (Objects.isNull(node)) {
            throw new IllegalStateException(MSG_STANDALONE_REDIS_REQUIRED);
        }
        RedisURI.Builder uri = RedisURI.builder()
                .withHost(node.getHost())
                .withPort(node.getPort())
                .withDatabase(node.getDatabase())
                .withSsl(redis.getSsl().isEnabled())
                .withTimeout(timeout);
        withCredentials(uri, details);
        log.info("Rate limits use Redis at {}:{} with a {} timeout", node.getHost(), node.getPort(), timeout);
        return uri.build();
    }

    /**
     * Fails when {@code details} names Sentinel, Cluster or master/replica nodes, none of which this client can use.
     *
     * @param details where Redis is
     * @throws IllegalStateException when any of those topologies is configured
     */
    private static void requireStandaloneTopology(DataRedisConnectionDetails details) {
        if (Stream.of(details.getSentinel(), details.getCluster(), details.getMasterReplica())
                .anyMatch(Objects::nonNull)) {
            throw new IllegalStateException(MSG_REDIS_TOPOLOGY_UNSUPPORTED);
        }
    }

    /**
     * Adds the password, and the username when there is one (Redis 6 ACL), to {@code uri}. Adds nothing when Redis
     * has no password, as in local runs.
     *
     * @param uri     the address being built
     * @param details where Redis is, with its credentials
     */
    private static void withCredentials(RedisURI.Builder uri, DataRedisConnectionDetails details) {
        String password = details.getPassword();
        if (StringUtils.isBlank(password)) {
            return;
        }
        String username = details.getUsername();
        if (StringUtils.isBlank(username)) {
            uri.withPassword(password.toCharArray());
            return;
        }
        uri.withAuthentication(username, password.toCharArray());
    }
}
