package com.crateo.auth.core.config;

import static com.crateo.auth.core.constant.security.RateLimitConstants.MSG_REDIS_TOPOLOGY_UNSUPPORTED;
import static com.crateo.auth.core.constant.security.RateLimitConstants.MSG_STANDALONE_REDIS_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.lettuce.core.RedisClient;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.data.redis.autoconfigure.DataRedisConnectionDetails;
import org.springframework.boot.data.redis.autoconfigure.DataRedisProperties;

/**
 * Unit tests for {@code RateLimitConfiguration}'s Lettuce client: built only for a standalone endpoint, with the
 * rate-limit timeout as its connect timeout, and with whichever credentials are configured. Building a client does not
 * connect, so no Redis is needed.
 */
class RateLimitConfigurationTest {

    private static final String HOST = "redis.internal";
    private static final int PORT = 6379;
    private static final Duration REDIS_TIMEOUT = Duration.ofMillis(500);
    private static final String USERNAME = "crateo";
    private static final String PASSWORD = "redis-secret";
    private static final int CAPACITY = 5;
    private static final Duration PERIOD = Duration.ofMinutes(1);
    private static final int BOTH_CREDENTIAL_BUILDS = 2;

    private final RateLimitConfiguration rateLimitConfiguration = new RateLimitConfiguration();
    private final DataRedisConnectionDetails details = mock(DataRedisConnectionDetails.class);

    /**
     * Verifies a standalone endpoint without a password gives a client using the rate-limit timeout, and no username
     * is read.
     */
    @Test
    void buildsClientWithoutCredentials() {
        when(details.getStandalone()).thenReturn(DataRedisConnectionDetails.Standalone.of(HOST, PORT));

        RedisClient client = build();

        assertThat(client.getOptions().getSocketOptions().getConnectTimeout()).isEqualTo(REDIS_TIMEOUT);
        verify(details, never()).getUsername();
        client.shutdown();
    }

    /**
     * Verifies a password without a username (Redis's default user) and a username with a password are both accepted.
     */
    @Test
    void buildsClientWithCredentials() {
        when(details.getStandalone()).thenReturn(DataRedisConnectionDetails.Standalone.of(HOST, PORT));
        when(details.getPassword()).thenReturn(PASSWORD);

        build().shutdown();
        when(details.getUsername()).thenReturn(USERNAME);
        build().shutdown();

        verify(details, times(BOTH_CREDENTIAL_BUILDS)).getUsername();
    }

    /**
     * Verifies a Sentinel, cluster or primary-replica setup is refused, since Bucket4j's Lettuce client here needs one
     * standalone node.
     */
    @Test
    void refusesNonStandaloneTopology() {
        DataRedisConnectionDetails.Sentinel sentinel = mock(DataRedisConnectionDetails.Sentinel.class);
        when(details.getSentinel()).thenReturn(sentinel);

        assertThatIllegalStateException().isThrownBy(this::build).withMessage(MSG_REDIS_TOPOLOGY_UNSUPPORTED);
    }

    /**
     * Verifies startup fails when no standalone endpoint is configured.
     */
    @Test
    void refusesMissingStandaloneEndpoint() {
        assertThatIllegalStateException().isThrownBy(this::build).withMessage(MSG_STANDALONE_REDIS_REQUIRED);
    }

    /**
     * Builds the client from the stubbed connection details and default Redis properties.
     *
     * @return the client
     */
    private RedisClient build() {
        AuthProperties properties = mock(AuthProperties.class);
        when(properties.rateLimit()).thenReturn(
                new AuthProperties.RateLimit(CAPACITY, PERIOD, CAPACITY, PERIOD, REDIS_TIMEOUT, CAPACITY, PERIOD));
        return rateLimitConfiguration.authRateLimitRedisClient(details, new DataRedisProperties(), properties);
    }
}
