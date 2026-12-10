package com.crateo.platform.core.cache;

import static com.crateo.platform.core.cache.CacheConstants.CACHE_SCAN_BATCH_SIZE;
import static com.crateo.platform.core.cache.CacheConstants.MIN_CACHE_TTL_SECONDS;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static com.crateo.platform.test.containers.ContainerConstants.REDIS_PORT;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.test.containers.RedisContainer;
import com.crateo.platform.test.containers.TestContainers;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.ReactiveRedisConnection;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Proves {@code RedisCachingTemplateService} on a real Redis: values round-trip as JSON with their TTL, generic types
 * read back typed, an unreadable value is a miss, removal is idempotent, pattern removal clears every match across
 * several {@code SCAN} batches and nothing else, and an {@code async} write lands.
 */
@Tag(INTEGRATION)
@Testcontainers
class RedisCachingTemplateServiceIntegrationTest {

    private static final String KEY = "crateo:test:cache:value";
    private static final String PATTERN = "crateo:test:cache:bulk:*";
    private static final String BULK_KEY_FORMAT = "crateo:test:cache:bulk:%d";
    private static final String OTHER_KEY = "crateo:test:other:value";
    private static final String OTHER_VALUE = "kept";
    /** More than two {@code SCAN} batches, so the walk and the batched {@code UNLINK} both repeat. */
    private static final int BULK_KEYS = 2 * CACHE_SCAN_BATCH_SIZE + 1;
    private static final Duration TTL = Duration.ofSeconds(MIN_CACHE_TTL_SECONDS);
    private static final Duration TIMEOUT = Duration.ofSeconds(2);
    private static final CachedValue VALUE = new CachedValue("name", 3);
    private static final Map<UUID, Long> VERSIONS = Map.of(
            UUID.fromString("0190a1b2-0000-7000-8000-000000000001"), 1L,
            UUID.fromString("0190a1b2-0000-7000-8000-000000000002"), 2L);

    @Container
    private static final RedisContainer REDIS = TestContainers.redis();

    private static LettuceConnectionFactory connections;
    private static ReactiveStringRedisTemplate redis;
    private static RedisCachingTemplateService redisCachingTemplateService;

    /**
     * Connects to the container and builds the service.
     */
    @BeforeAll
    static void setUp() {
        connections = new LettuceConnectionFactory(
                new RedisStandaloneConfiguration(REDIS.getHost(), REDIS.getMappedPort(REDIS_PORT)));
        connections.afterPropertiesSet();
        connections.start();
        redis = new ReactiveStringRedisTemplate(connections);
        redisCachingTemplateService = new RedisCachingTemplateService(redis, JsonMapper.builder().build());
    }

    /**
     * Closes the connection.
     */
    @AfterAll
    static void tearDown() {
        connections.destroy();
    }

    /**
     * Empties Redis, so each test starts clean.
     */
    @BeforeEach
    void flush() {
        try (ReactiveRedisConnection connection = connections.getReactiveConnection()) {
            connection.serverCommands().flushAll().block();
        }
    }

    /**
     * Verifies a stored value reads back equal, and is stored with an expiry no longer than its TTL.
     */
    @Test
    void valueRoundTripsWithTtl() {
        assertThat(redisCachingTemplateService.set(VALUE, KEY, TTL, TIMEOUT)).isTrue();

        assertThat(redisCachingTemplateService.get(KEY, CachedValue.class, TIMEOUT)).contains(VALUE);
        Duration expiry = redis.getExpire(KEY).block();
        assertThat(expiry).isPositive().isLessThanOrEqualTo(TTL);
    }

    /**
     * Verifies a generic value reads back with its key and value types, not as strings and untyped numbers.
     */
    @Test
    void genericValueReadsBackTyped() {
        redisCachingTemplateService.set(VERSIONS, KEY, TTL, TIMEOUT);

        assertThat(redisCachingTemplateService.get(KEY, new TypeReference<Map<UUID, Long>>() {
        }, TIMEOUT)).contains(VERSIONS);
    }

    /**
     * Verifies a missing key and a value not readable as the asked type are both misses.
     */
    @Test
    void missingOrUnreadableValueIsEmpty() {
        assertThat(redisCachingTemplateService.get(KEY, CachedValue.class, TIMEOUT)).isEmpty();

        redisCachingTemplateService.set(VALUE, KEY, TTL, TIMEOUT);
        assertThat(redisCachingTemplateService.get(KEY, Long.class, TIMEOUT)).isEmpty();
    }

    /**
     * Verifies {@code remove} deletes the value and succeeds again once it is gone.
     */
    @Test
    void removeIsIdempotent() {
        redisCachingTemplateService.set(VALUE, KEY, TTL, TIMEOUT);

        assertThat(redisCachingTemplateService.remove(KEY, TIMEOUT)).isTrue();
        assertThat(redisCachingTemplateService.get(KEY, CachedValue.class, TIMEOUT)).isEmpty();
        assertThat(redisCachingTemplateService.remove(KEY, TIMEOUT)).isTrue();
    }

    /**
     * Verifies {@code removeByPattern} removes every match across several batches and leaves other keys alone.
     */
    @Test
    void removeByPatternClearsOnlyMatches() {
        List<String> bulkKeys = IntStream.range(0, BULK_KEYS).mapToObj(i -> String.format(BULK_KEY_FORMAT, i)).toList();
        redis.opsForValue().multiSet(bulkKeys.stream().collect(Collectors.toMap(Function.identity(),
                Function.identity()))).block();
        redis.opsForValue().set(OTHER_KEY, OTHER_VALUE).block();

        assertThat(redisCachingTemplateService.removeByPattern(PATTERN, TIMEOUT)).isTrue();

        assertThat(redis.countExistingKeys(bulkKeys).block()).isZero();
        assertThat(redis.opsForValue().get(OTHER_KEY).block()).isEqualTo(OTHER_VALUE);
    }

    /**
     * Verifies an {@code async} write lands. The client shares one connection and Redis runs its commands in order,
     * so a read sent after the write sees it without waiting.
     */
    @Test
    void asyncWriteLands() {
        assertThat(redisCachingTemplateService.set(true, VALUE, KEY, TTL, TIMEOUT)).isTrue();

        assertThat(redisCachingTemplateService.get(KEY, CachedValue.class, TIMEOUT)).contains(VALUE);
    }

    /**
     * A cached value.
     *
     * @param name  a text field
     * @param count a number field
     */
    record CachedValue(String name, int count) {
    }
}
