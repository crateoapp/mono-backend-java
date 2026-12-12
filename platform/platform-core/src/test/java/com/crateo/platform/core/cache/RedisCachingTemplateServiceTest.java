package com.crateo.platform.core.cache;

import static com.crateo.platform.core.cache.CacheConstants.CACHE_GENERATION_KEY_FORMAT;
import static com.crateo.platform.core.cache.CacheConstants.CACHE_SCAN_BATCH_SIZE;
import static com.crateo.platform.core.cache.CacheConstants.MIN_CACHE_TTL_SECONDS;
import static com.crateo.platform.core.cache.CacheConstants.NO_GENERATION;
import static com.crateo.platform.core.cache.CacheConstants.NO_KEYS_REMOVED;
import static com.crateo.platform.core.cache.CacheConstants.SCRIPT_APPLIED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.LongStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.script.RedisScript;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests {@code RedisCachingTemplateService} against a mocked reactive Redis client: what each call sends, how Redis's
 * answers become a result, and that every failure (a store failure, a timeout, an unserialisable or unreadable value)
 * is logged on one line with its type and without a stack, and reported as {@code false}, empty or
 * {@code Unavailable}, never thrown. Covers the plain methods and the generational ones ({@code MGET} reads, the
 * generation scripts), and that pattern removal never unlinks a generational key or counter.
 * Argument constraints run only through the Spring proxy, so {@code RedisCachingTemplateServiceContextTest} covers
 * them; {@code RedisCachingTemplateServiceIntegrationTest} covers a real Redis.
 */
class RedisCachingTemplateServiceTest {

    private static final String KEY = "crateo:test:value";
    private static final String PATTERN = "crateo:test:*";
    private static final GenerationalKey GENERATIONAL_KEY = new GenerationalKey("crateo:test:cache:value");
    private static final String COUNTER_KEY = String.format(CACHE_GENERATION_KEY_FORMAT, GENERATIONAL_KEY.value());
    private static final List<String> GENERATIONAL_KEYS = List.of(GENERATIONAL_KEY.value(), COUNTER_KEY);
    private static final long GENERATION = 3L;
    private static final String NOT_A_NUMBER = "three";
    private static final long SCRIPT_REFUSED = 0L;
    /** The failed, empty and slow {@code MGET} answers stubbed in turn. */
    private static final int FAILED_READS = 3;
    private static final String REDIS_DOWN = "Redis is down";
    private static final String NOT_JSON = "{not json";
    private static final String JSON_NULL = "null";
    private static final String MAP_JSON = "{\"a\":1}";
    private static final String MAP_ENTRY_KEY = "a";
    private static final String SERIALISE_FAILURE = "cannot serialise";
    /** One numbered key under {@code PATTERN}. */
    private static final String KEY_FORMAT = "crateo:test:%d";
    private static final long ONE_KEY = 1L;
    /** The failure log's arguments are operation, key, failure type, message: the type is the third. */
    private static final int FAILURE_TYPE_ARGUMENT = 2;
    private static final Duration TTL = Duration.ofSeconds(MIN_CACHE_TTL_SECONDS);
    /** Short, so the tests that wait it out stay fast. */
    private static final Duration TIMEOUT = Duration.ofMillis(50);
    private static final CachedValue VALUE = new CachedValue("name", 3);

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final Logger logger = (Logger) LoggerFactory.getLogger(RedisCachingTemplateService.class);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    private ReactiveStringRedisTemplate redis;
    private ReactiveValueOperations<String, String> values;
    private RedisCachingTemplateService redisCachingTemplateService;

    /**
     * Mocks Redis's value operations, builds the service on them, and captures its log.
     */
    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redis = mock(ReactiveStringRedisTemplate.class);
        values = mock(ReactiveValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        redisCachingTemplateService = new RedisCachingTemplateService(redis, jsonMapper);
        appender.start();
        logger.addAppender(appender);
    }

    /**
     * Stops capturing the log, so no other test sees it.
     */
    @AfterEach
    void restoreLog() {
        logger.detachAppender(appender);
    }

    /**
     * Verifies {@code set} writes the value's JSON under the key with the TTL, and reports Redis's acknowledgement.
     */
    @Test
    void setWritesJsonWithTtl() {
        when(values.set(KEY, jsonMapper.writeValueAsString(VALUE), TTL)).thenReturn(Mono.just(true));

        assertThat(redisCachingTemplateService.set(VALUE, KEY, TTL, TIMEOUT)).isTrue();
        verify(values).set(KEY, jsonMapper.writeValueAsString(VALUE), TTL);
        assertThat(appender.list).isEmpty();
    }

    /**
     * Verifies a write Redis answers with {@code false}, or with nothing, is reported as not stored.
     */
    @Test
    void setNotAcknowledgedIsFalse() {
        when(values.set(eq(KEY), anyString(), eq(TTL))).thenReturn(Mono.just(false), Mono.empty());

        assertThat(redisCachingTemplateService.set(VALUE, KEY, TTL, TIMEOUT)).isFalse();
        assertThat(redisCachingTemplateService.set(VALUE, KEY, TTL, TIMEOUT)).isFalse();
    }

    /**
     * Verifies a failed synchronous write is {@code false} and logged on one line, without a stack.
     */
    @Test
    void setStoreFailureIsFalseAndLoggedOnOneLine() {
        when(values.set(eq(KEY), anyString(), eq(TTL)))
                .thenReturn(Mono.error(new RedisConnectionFailureException(REDIS_DOWN)));

        assertThat(redisCachingTemplateService.set(VALUE, KEY, TTL, TIMEOUT)).isFalse();
        assertLoggedOnOneLine(RedisConnectionFailureException.class);
    }

    /**
     * Verifies a write still running at the timeout is cancelled, {@code false}, and logged on one line.
     */
    @Test
    void slowSetIsCancelledAndFalse() {
        AtomicBoolean cancelled = new AtomicBoolean();
        when(values.set(eq(KEY), anyString(), eq(TTL)))
                .thenReturn(Mono.<Boolean>never().doOnCancel(() -> cancelled.set(true)));

        assertThat(redisCachingTemplateService.set(VALUE, KEY, TTL, TIMEOUT)).isFalse();
        assertThat(cancelled).isTrue();
        assertLoggedOnOneLine(QueryTimeoutException.class);
    }

    /**
     * Verifies a value that can't be serialised is {@code false}, logged on one line, and never sent to Redis,
     * even for an {@code async} write.
     */
    @Test
    void unserialisableValueIsFalseAndNeverSent() {
        assertThat(redisCachingTemplateService.set(new Unserialisable(), KEY, TTL, TIMEOUT)).isFalse();
        assertThat(redisCachingTemplateService.set(true, new Unserialisable(), KEY, TTL, TIMEOUT)).isFalse();

        verifyNoInteractions(values);
        assertLoggedTwiceOnOneLine(DatabindException.class);
    }

    /**
     * Verifies an {@code async} write returns {@code true} before Redis answers, and a failure that comes later is
     * still logged.
     */
    @Test
    void asyncSetReturnsAtOnceAndLogsLaterFailure() {
        Sinks.One<Boolean> reply = Sinks.one();
        when(values.set(eq(KEY), anyString(), eq(TTL))).thenReturn(reply.asMono());

        assertThat(redisCachingTemplateService.set(true, VALUE, KEY, TTL, TIMEOUT)).isTrue();
        assertThat(appender.list).isEmpty();

        reply.tryEmitError(new RedisConnectionFailureException(REDIS_DOWN));
        assertLoggedOnOneLine(RedisConnectionFailureException.class);
    }

    /**
     * Verifies {@code get} reads the JSON under the key as the given class.
     */
    @Test
    void getReadsClass() {
        when(values.get(KEY)).thenReturn(Mono.just(jsonMapper.writeValueAsString(VALUE)));

        assertThat(redisCachingTemplateService.get(KEY, CachedValue.class, TIMEOUT)).contains(VALUE);
    }

    /**
     * Verifies {@code get} reads the JSON under the key as the given generic type.
     */
    @Test
    void getReadsTypeReference() {
        when(values.get(KEY)).thenReturn(Mono.just(MAP_JSON));

        Optional<Map<String, Long>> read = redisCachingTemplateService.get(KEY, new TypeReference<>() {
        }, TIMEOUT);

        assertThat(read).contains(Map.of(MAP_ENTRY_KEY, ONE_KEY));
    }

    /**
     * Verifies a missing key and a stored JSON {@code null} are both empty, without a log.
     */
    @Test
    void missingOrNullValueIsEmpty() {
        when(values.get(KEY)).thenReturn(Mono.empty(), Mono.just(JSON_NULL));

        assertThat(redisCachingTemplateService.get(KEY, CachedValue.class, TIMEOUT)).isEmpty();
        assertThat(redisCachingTemplateService.get(KEY, CachedValue.class, TIMEOUT)).isEmpty();
        assertThat(appender.list).isEmpty();
    }

    /**
     * Verifies a stored value that isn't readable as the type is empty and logged on one line.
     */
    @Test
    void unreadableValueIsEmptyAndLoggedOnOneLine() {
        when(values.get(KEY)).thenReturn(Mono.just(NOT_JSON));

        assertThat(redisCachingTemplateService.get(KEY, CachedValue.class, TIMEOUT)).isEmpty();
        assertLoggedOnOneLine(StreamReadException.class);
    }

    /**
     * Verifies a failed read is empty and logged on one line.
     */
    @Test
    void getStoreFailureIsEmpty() {
        when(values.get(KEY)).thenReturn(Mono.error(new RedisConnectionFailureException(REDIS_DOWN)));

        assertThat(redisCachingTemplateService.get(KEY, CachedValue.class, TIMEOUT)).isEmpty();
        assertLoggedOnOneLine(RedisConnectionFailureException.class);
    }

    /**
     * Verifies a read still running at the timeout is cancelled and empty.
     */
    @Test
    void slowGetIsCancelledAndEmpty() {
        AtomicBoolean cancelled = new AtomicBoolean();
        when(values.get(KEY)).thenReturn(Mono.<String>never().doOnCancel(() -> cancelled.set(true)));

        assertThat(redisCachingTemplateService.get(KEY, CachedValue.class, TIMEOUT)).isEmpty();
        assertThat(cancelled).isTrue();
        assertLoggedOnOneLine(QueryTimeoutException.class);
    }

    /**
     * Verifies {@code remove} unlinks the key and is {@code true} whether or not it existed.
     */
    @Test
    void removeUnlinksKey() {
        when(redis.unlink(KEY)).thenReturn(Mono.just(ONE_KEY), Mono.just(NO_KEYS_REMOVED));

        assertThat(redisCachingTemplateService.remove(KEY, TIMEOUT)).isTrue();
        assertThat(redisCachingTemplateService.remove(KEY, TIMEOUT)).isTrue();
        verify(redis, times(2)).unlink(KEY);
    }

    /**
     * Verifies a failed synchronous removal is {@code false}, while an {@code async} one returns {@code true} and logs
     * the failure.
     */
    @Test
    void removeFailureIsFalseUnlessAsync() {
        when(redis.unlink(KEY)).thenReturn(Mono.error(new RedisConnectionFailureException(REDIS_DOWN)));

        assertThat(redisCachingTemplateService.remove(KEY, TIMEOUT)).isFalse();
        assertThat(redisCachingTemplateService.remove(true, KEY, TIMEOUT)).isTrue();
        assertLoggedTwiceOnOneLine(RedisConnectionFailureException.class);
    }

    /**
     * Verifies {@code removeByPattern} scans with the pattern and the batch size, unlinks the matches one batch at a
     * time, and logs how many keys went.
     */
    @Test
    void removeByPatternUnlinksInBatches() {
        long matches = CACHE_SCAN_BATCH_SIZE + ONE_KEY;
        when(redis.scan(any(ScanOptions.class))).thenReturn(Flux.fromIterable(keys(matches)));
        when(redis.unlink(any(String[].class)))
                .thenReturn(Mono.just((long) CACHE_SCAN_BATCH_SIZE), Mono.just(ONE_KEY));

        assertThat(redisCachingTemplateService.removeByPattern(PATTERN, TIMEOUT)).isTrue();

        ArgumentCaptor<ScanOptions> options = ArgumentCaptor.forClass(ScanOptions.class);
        verify(redis).scan(options.capture());
        assertThat(options.getValue().getPattern()).isEqualTo(PATTERN);
        assertThat(options.getValue().getCount()).isEqualTo(CACHE_SCAN_BATCH_SIZE);
        verify(redis, times(2)).unlink(any(String[].class));
        assertThat(appender.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getArgumentArray()).startsWith(matches);
        });
    }

    /**
     * Verifies a pattern matching nothing unlinks nothing and is {@code true}.
     */
    @Test
    void removeByPatternWithNoMatchesIsTrue() {
        when(redis.scan(any(ScanOptions.class))).thenReturn(Flux.empty());

        assertThat(redisCachingTemplateService.removeByPattern(PATTERN, TIMEOUT)).isTrue();
        verify(redis, never()).unlink(any(String[].class));
    }

    /**
     * Verifies a failed scan is {@code false} synchronously, {@code true} with {@code async}, and logged both times.
     */
    @Test
    void removeByPatternFailureIsFalseUnlessAsync() {
        when(redis.scan(any(ScanOptions.class)))
                .thenReturn(Flux.error(new RedisConnectionFailureException(REDIS_DOWN)));

        assertThat(redisCachingTemplateService.removeByPattern(PATTERN, TIMEOUT)).isFalse();
        assertThat(redisCachingTemplateService.removeByPattern(true, PATTERN, TIMEOUT)).isTrue();
        assertLoggedTwiceOnOneLine(RedisConnectionFailureException.class);
    }

    /**
     * Verifies {@code removeByPattern} unlinks only plain keys among the matches, never a generational value or its
     * counter.
     */
    @Test
    void removeByPatternSkipsGenerationalKeys() {
        when(redis.scan(any(ScanOptions.class))).thenReturn(Flux.just(KEY, GENERATIONAL_KEY.value(), COUNTER_KEY));
        when(redis.unlink(any(String[].class))).thenReturn(Mono.just(ONE_KEY));

        assertThat(redisCachingTemplateService.removeByPattern(PATTERN, TIMEOUT)).isTrue();

        verify(redis).unlink(KEY);
    }

    /**
     * Verifies {@code getWithGeneration} reads value and counter with one {@code MGET}, and a stored value is a hit,
     * through either type form.
     */
    @Test
    void getWithGenerationReadsHit() {
        stubMultiGet(jsonMapper.writeValueAsString(VALUE), String.valueOf(GENERATION));

        assertThat(redisCachingTemplateService.getWithGeneration(GENERATIONAL_KEY, CachedValue.class, TIMEOUT))
                .isEqualTo(new GenerationalRead.Hit<>(VALUE));
        assertThat(redisCachingTemplateService.getWithGeneration(GENERATIONAL_KEY, new TypeReference<CachedValue>() {
        }, TIMEOUT)).isEqualTo(new GenerationalRead.Hit<>(VALUE));
        verify(values, times(2)).multiGet(GENERATIONAL_KEYS);
        assertThat(appender.list).isEmpty();
    }

    /**
     * Verifies a missing value is a miss carrying the counter, and a missing counter reads as {@code NO_GENERATION}.
     */
    @Test
    void getWithGenerationMissCarriesCounter() {
        stubMultiGet(null, String.valueOf(GENERATION));
        assertThat(redisCachingTemplateService.getWithGeneration(GENERATIONAL_KEY, CachedValue.class, TIMEOUT))
                .isEqualTo(new GenerationalRead.Miss<CachedValue>(GENERATION));

        stubMultiGet(null, null);
        assertThat(redisCachingTemplateService.getWithGeneration(GENERATIONAL_KEY, CachedValue.class, TIMEOUT))
                .isEqualTo(new GenerationalRead.Miss<CachedValue>(NO_GENERATION));
    }

    /**
     * Verifies a stored JSON {@code null} is a quiet miss, and an unreadable value a miss logged on one line, so the
     * caller reloads and overwrites it.
     */
    @Test
    void getWithGenerationNullOrUnreadableValueIsMiss() {
        stubMultiGet(JSON_NULL, String.valueOf(GENERATION));
        assertThat(redisCachingTemplateService.getWithGeneration(GENERATIONAL_KEY, CachedValue.class, TIMEOUT))
                .isEqualTo(new GenerationalRead.Miss<CachedValue>(GENERATION));
        assertThat(appender.list).isEmpty();

        stubMultiGet(NOT_JSON, String.valueOf(GENERATION));
        assertThat(redisCachingTemplateService.getWithGeneration(GENERATIONAL_KEY, CachedValue.class, TIMEOUT))
                .isEqualTo(new GenerationalRead.Miss<CachedValue>(GENERATION));
        assertLoggedOnOneLine(StreamReadException.class);
    }

    /**
     * Verifies a counter that isn't a number is {@code Unavailable}, since no write-back could be guarded, and logged.
     */
    @Test
    void getWithGenerationBadCounterIsUnavailable() {
        stubMultiGet(jsonMapper.writeValueAsString(VALUE), NOT_A_NUMBER);

        assertThat(redisCachingTemplateService.getWithGeneration(GENERATIONAL_KEY, CachedValue.class, TIMEOUT))
                .isEqualTo(new GenerationalRead.Unavailable<CachedValue>());
        assertLoggedOnOneLine(NumberFormatException.class);
    }

    /**
     * Verifies a failed, empty or slow {@code MGET} is {@code Unavailable}, each logged.
     */
    @Test
    void getWithGenerationStoreFailureIsUnavailable() {
        when(values.multiGet(GENERATIONAL_KEYS)).thenReturn(
                Mono.error(new RedisConnectionFailureException(REDIS_DOWN)), Mono.empty(), Mono.never());

        for (int call = 0; call < FAILED_READS; call++) {
            assertThat(redisCachingTemplateService.getWithGeneration(GENERATIONAL_KEY, CachedValue.class, TIMEOUT))
                    .isEqualTo(new GenerationalRead.Unavailable<CachedValue>());
        }
        assertThat(appender.list).extracting(event -> event.getArgumentArray()[FAILURE_TYPE_ARGUMENT])
                .containsExactly(RedisConnectionFailureException.class.getSimpleName(),
                        NoSuchElementException.class.getSimpleName(), QueryTimeoutException.class.getSimpleName());
    }

    /**
     * Verifies {@code setIfGeneration} runs the script on the value and its counter with the generation, the JSON and
     * the TTL in milliseconds, and reports whether it stored, logging a refusal at info.
     */
    @Test
    void setIfGenerationRunsScript() {
        List<String> args = List.of(String.valueOf(GENERATION), jsonMapper.writeValueAsString(VALUE),
                String.valueOf(TTL.toMillis()));
        doReturn(Flux.just(SCRIPT_APPLIED), Flux.just(SCRIPT_REFUSED))
                .when(redis).execute(anyScript(), eq(GENERATIONAL_KEYS), eq(args));

        assertThat(redisCachingTemplateService.setIfGeneration(VALUE, GENERATIONAL_KEY, GENERATION, TTL, TIMEOUT))
                .isTrue();
        assertThat(appender.list).isEmpty();
        assertThat(redisCachingTemplateService.setIfGeneration(VALUE, GENERATIONAL_KEY, GENERATION, TTL, TIMEOUT))
                .isFalse();
        assertThat(appender.list).singleElement()
                .satisfies(event -> assertThat(event.getLevel()).isEqualTo(Level.INFO));
    }

    /**
     * Verifies a failed {@code setIfGeneration} is {@code false} and logged, an {@code async} one {@code true}, and
     * an unserialisable value never sent.
     */
    @Test
    void setIfGenerationFailureIsFalseUnlessAsync() {
        doReturn(Flux.error(new RedisConnectionFailureException(REDIS_DOWN)))
                .when(redis).execute(anyScript(), eq(GENERATIONAL_KEYS), anyList());

        assertThat(redisCachingTemplateService.setIfGeneration(VALUE, GENERATIONAL_KEY, GENERATION, TTL, TIMEOUT))
                .isFalse();
        assertThat(redisCachingTemplateService.setIfGeneration(true, VALUE, GENERATIONAL_KEY, GENERATION, TTL,
                TIMEOUT)).isTrue();
        assertThat(redisCachingTemplateService.setIfGeneration(new Unserialisable(), GENERATIONAL_KEY, GENERATION,
                TTL, TIMEOUT)).isFalse();
        assertThat(appender.list).hasSize(3).allSatisfy(event -> assertThat(event.getLevel()).isEqualTo(Level.ERROR));
    }

    /**
     * Verifies {@code invalidate} runs its script on the value and counter with the counter's TTL in milliseconds,
     * and a failure is {@code false} and logged.
     */
    @Test
    void invalidateRunsScript() {
        List<String> args = List.of(String.valueOf(TTL.toMillis()));
        doReturn(Flux.just(SCRIPT_APPLIED), Flux.error(new RedisConnectionFailureException(REDIS_DOWN)))
                .when(redis).execute(anyScript(), eq(GENERATIONAL_KEYS), eq(args));

        assertThat(redisCachingTemplateService.invalidate(GENERATIONAL_KEY, TTL, TIMEOUT)).isTrue();
        assertThat(redisCachingTemplateService.invalidate(GENERATIONAL_KEY, TTL, TIMEOUT)).isFalse();
        assertLoggedOnOneLine(RedisConnectionFailureException.class);
    }

    /**
     * Verifies {@code setIfGreater} runs its script on the key alone with the number and the TTL in milliseconds,
     * reports {@code true} whether the script stored or kept a larger number, and a failure is {@code false} and
     * logged.
     */
    @Test
    void setIfGreaterRunsScript() {
        List<String> args = List.of(String.valueOf(GENERATION), String.valueOf(TTL.toMillis()));
        doReturn(Flux.just(SCRIPT_APPLIED), Flux.just(SCRIPT_REFUSED),
                Flux.error(new RedisConnectionFailureException(REDIS_DOWN)))
                .when(redis).execute(anyScript(), eq(List.of(KEY)), eq(args));

        assertThat(redisCachingTemplateService.setIfGreater(GENERATION, KEY, TTL, TIMEOUT)).isTrue();
        assertThat(redisCachingTemplateService.setIfGreater(GENERATION, KEY, TTL, TIMEOUT)).isTrue();
        assertThat(redisCachingTemplateService.setIfGreater(GENERATION, KEY, TTL, TIMEOUT)).isFalse();
        assertLoggedOnOneLine(RedisConnectionFailureException.class);
    }

    /**
     * Stubs the {@code MGET} of the generational key and its counter to answer {@code value} and {@code counter}.
     *
     * @param value   the stored JSON, or {@code null} when missing
     * @param counter the stored counter, or {@code null} when missing
     */
    private void stubMultiGet(String value, String counter) {
        when(values.multiGet(GENERATIONAL_KEYS)).thenReturn(Mono.just(Arrays.asList(value, counter)));
    }

    /**
     * Matches any script, picking the {@code RedisScript} overload of {@code execute}.
     *
     * @return the matcher's placeholder
     */
    private static RedisScript<Long> anyScript() {
        return any();
    }

    /**
     * Lists {@code count} keys under the test pattern.
     *
     * @param count how many keys
     * @return the keys
     */
    private static List<String> keys(long count) {
        return LongStream.range(0, count).mapToObj(i -> String.format(KEY_FORMAT, i)).toList();
    }

    /**
     * Asserts the only captured log event is a one-line error naming {@code failure}.
     *
     * @param failure the type of the failure logged
     */
    private void assertLoggedOnOneLine(Class<? extends Throwable> failure) {
        assertThat(appender.list).singleElement().satisfies(event -> assertErrorOnOneLine(event, failure));
    }

    /**
     * Asserts exactly two log events were captured, the sync and the {@code async} call's, each a one-line error
     * naming {@code failure}.
     *
     * @param failure the type of the failure logged
     */
    private void assertLoggedTwiceOnOneLine(Class<? extends Throwable> failure) {
        assertThat(appender.list).hasSize(2).allSatisfy(event -> assertErrorOnOneLine(event, failure));
    }

    /**
     * Asserts {@code event} is an error logged without a stack, as every failure is, naming {@code failure} by its
     * simple class name.
     *
     * @param event   the log event
     * @param failure the type of the failure logged
     */
    private static void assertErrorOnOneLine(ILoggingEvent event, Class<? extends Throwable> failure) {
        assertThat(event.getLevel()).isEqualTo(Level.ERROR);
        assertThat(event.getThrowableProxy()).isNull();
        assertThat(event.getArgumentArray()[FAILURE_TYPE_ARGUMENT]).isEqualTo(failure.getSimpleName());
    }

    /**
     * A cached value.
     *
     * @param name  a text field
     * @param count a number field
     */
    record CachedValue(String name, int count) {
    }

    /**
     * A value Jackson can't serialise: its only property throws.
     */
    static class Unserialisable {

        /**
         * Fails, so serialising the object fails.
         *
         * @return never
         */
        public String getValue() {
            throw new IllegalStateException(SERIALISE_FAILURE);
        }
    }
}
