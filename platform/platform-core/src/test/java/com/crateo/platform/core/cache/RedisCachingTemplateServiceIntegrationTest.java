package com.crateo.platform.core.cache;

import static com.crateo.platform.core.cache.CacheConstants.CACHE_GENERATION_KEY_FORMAT;
import static com.crateo.platform.core.cache.CacheConstants.CACHE_SCAN_BATCH_SIZE;
import static com.crateo.platform.core.cache.CacheConstants.MIN_CACHE_TTL_SECONDS;
import static com.crateo.platform.core.cache.CacheConstants.NO_GENERATION;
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
 * several {@code SCAN} batches and nothing else (never a generational key or counter), an {@code async} write lands,
 * the generation scripts store, refuse and invalidate as documented, and {@code setIfGreater} only ever raises a
 * number.
 */
@Tag(INTEGRATION)
@Testcontainers
class RedisCachingTemplateServiceIntegrationTest {

    private static final String KEY = "crateo:test:value";
    private static final String PATTERN = "crateo:test:bulk:*";
    private static final String BULK_KEY_FORMAT = "crateo:test:bulk:%d";
    private static final String OTHER_KEY = "crateo:test:other:value";
    /** Matches every plain test key and the generational ones too, which {@code removeByPattern} must skip. */
    private static final String MODULE_PATTERN = "crateo:test:*";
    private static final GenerationalKey GENERATIONAL_KEY = new GenerationalKey("crateo:test:cache:value");
    private static final String COUNTER_KEY = String.format(CACHE_GENERATION_KEY_FORMAT, GENERATIONAL_KEY.value());
    private static final long FIRST_GENERATION = 1L;
    private static final String OTHER_VALUE = "kept";
    /** More than two {@code SCAN} batches, so the walk and the batched {@code UNLINK} both repeat. */
    private static final int BULK_KEYS = 2 * CACHE_SCAN_BATCH_SIZE + 1;
    private static final Duration TTL = Duration.ofSeconds(MIN_CACHE_TTL_SECONDS);
    /** Longer than {@code TTL}, so a kept value is told apart by its expiry. */
    private static final Duration LONG_TTL = Duration.ofMinutes(1);
    private static final long LOWER_VERSION = 3L;
    private static final long HIGHER_VERSION = 7L;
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
     * Verifies a fresh generational key reads as a miss at generation {@code 0} (no counter yet), a write-back at that
     * generation stores the value with its TTL, and the value then reads back as a hit.
     */
    @Test
    void generationalValueRoundTrips() {
        assertThat(redisCachingTemplateService.getWithGeneration(GENERATIONAL_KEY, CachedValue.class, TIMEOUT))
                .isEqualTo(new GenerationalRead.Miss<CachedValue>(NO_GENERATION));

        assertThat(redisCachingTemplateService.setIfGeneration(VALUE, GENERATIONAL_KEY, NO_GENERATION, TTL, TIMEOUT))
                .isTrue();

        assertThat(redisCachingTemplateService.getWithGeneration(GENERATIONAL_KEY, CachedValue.class, TIMEOUT))
                .isEqualTo(new GenerationalRead.Hit<>(VALUE));
        assertThat(redis.getExpire(GENERATIONAL_KEY.value()).block()).isPositive().isLessThanOrEqualTo(TTL);
        assertThat(redis.hasKey(COUNTER_KEY).block()).isFalse();
    }

    /**
     * Verifies {@code invalidate} removes the value and bumps the counter, with the counter's TTL, so a write-back
     * read before it is refused and one read after it is stored.
     */
    @Test
    void invalidateRefusesStaleWriteBack() {
        redisCachingTemplateService.setIfGeneration(VALUE, GENERATIONAL_KEY, NO_GENERATION, TTL, TIMEOUT);

        assertThat(redisCachingTemplateService.invalidate(GENERATIONAL_KEY, TTL, TIMEOUT)).isTrue();

        assertThat(redisCachingTemplateService.getWithGeneration(GENERATIONAL_KEY, CachedValue.class, TIMEOUT))
                .isEqualTo(new GenerationalRead.Miss<CachedValue>(FIRST_GENERATION));
        assertThat(redis.getExpire(COUNTER_KEY).block()).isPositive().isLessThanOrEqualTo(TTL);
        assertThat(redisCachingTemplateService.setIfGeneration(VALUE, GENERATIONAL_KEY, NO_GENERATION, TTL, TIMEOUT))
                .isFalse();
        assertThat(redis.hasKey(GENERATIONAL_KEY.value()).block()).isFalse();
        assertThat(redisCachingTemplateService.setIfGeneration(VALUE, GENERATIONAL_KEY, FIRST_GENERATION, TTL,
                TIMEOUT)).isTrue();
    }

    /**
     * Verifies {@code removeByPattern} skips a generational value and its counter even when the pattern matches
     * them, since a deleted counter would let a stale write-back through.
     */
    @Test
    void removeByPatternSkipsGenerationalKeys() {
        redisCachingTemplateService.set(VALUE, KEY, TTL, TIMEOUT);
        redisCachingTemplateService.invalidate(GENERATIONAL_KEY, TTL, TIMEOUT);
        redisCachingTemplateService.setIfGeneration(VALUE, GENERATIONAL_KEY, FIRST_GENERATION, TTL, TIMEOUT);

        assertThat(redisCachingTemplateService.removeByPattern(MODULE_PATTERN, TIMEOUT)).isTrue();

        assertThat(redis.hasKey(KEY).block()).isFalse();
        assertThat(redis.hasKey(GENERATIONAL_KEY.value()).block()).isTrue();
        assertThat(redis.hasKey(COUNTER_KEY).block()).isTrue();
    }

    /**
     * Verifies {@code setIfGreater} on a missing key stores the number with its TTL, readable as a {@code Long}.
     */
    @Test
    void setIfGreaterStoresOnMissingKey() {
        assertThat(redisCachingTemplateService.setIfGreater(LOWER_VERSION, KEY, TTL, TIMEOUT)).isTrue();

        assertThat(redisCachingTemplateService.get(KEY, Long.class, TIMEOUT)).contains(LOWER_VERSION);
        assertThat(redis.getExpire(KEY).block()).isPositive().isLessThanOrEqualTo(TTL);
    }

    /**
     * Verifies a higher number replaces a lower one, and a lower one arriving last keeps the higher one and its TTL.
     */
    @Test
    void setIfGreaterNeverLowersTheValue() {
        redisCachingTemplateService.setIfGreater(LOWER_VERSION, KEY, TTL, TIMEOUT);

        assertThat(redisCachingTemplateService.setIfGreater(HIGHER_VERSION, KEY, LONG_TTL, TIMEOUT)).isTrue();
        assertThat(redisCachingTemplateService.setIfGreater(LOWER_VERSION, KEY, TTL, TIMEOUT)).isTrue();

        assertThat(redisCachingTemplateService.get(KEY, Long.class, TIMEOUT)).contains(HIGHER_VERSION);
        assertThat(redis.getExpire(KEY).block()).isGreaterThan(TTL);
    }

    /**
     * Verifies an equal number keeps the stored one, and a value that isn't a number is overwritten.
     */
    @Test
    void setIfGreaterKeepsEqualAndOverwritesNonNumber() {
        redisCachingTemplateService.setIfGreater(HIGHER_VERSION, KEY, LONG_TTL, TIMEOUT);
        assertThat(redisCachingTemplateService.setIfGreater(HIGHER_VERSION, KEY, TTL, TIMEOUT)).isTrue();
        assertThat(redis.getExpire(KEY).block()).isGreaterThan(TTL);

        redis.opsForValue().set(KEY, OTHER_VALUE).block();
        assertThat(redisCachingTemplateService.setIfGreater(LOWER_VERSION, KEY, TTL, TIMEOUT)).isTrue();
        assertThat(redisCachingTemplateService.get(KEY, Long.class, TIMEOUT)).contains(LOWER_VERSION);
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
