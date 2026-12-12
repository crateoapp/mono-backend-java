package com.crateo.platform.core.cache;

import static com.crateo.platform.core.cache.CacheConstants.CACHE_GENERATION_KEY_FORMAT;
import static com.crateo.platform.core.cache.CacheConstants.CACHE_SCAN_BATCH_SIZE;
import static com.crateo.platform.core.cache.CacheConstants.GENERATION_INDEX;
import static com.crateo.platform.core.cache.CacheConstants.INVALIDATE_SCRIPT;
import static com.crateo.platform.core.cache.CacheConstants.MSG_CACHE_TIMEOUT;
import static com.crateo.platform.core.cache.CacheConstants.NO_GENERATION;
import static com.crateo.platform.core.cache.CacheConstants.NO_KEYS_REMOVED;
import static com.crateo.platform.core.cache.CacheConstants.OP_GET;
import static com.crateo.platform.core.cache.CacheConstants.OP_GET_WITH_GENERATION;
import static com.crateo.platform.core.cache.CacheConstants.OP_INVALIDATE;
import static com.crateo.platform.core.cache.CacheConstants.OP_REMOVE;
import static com.crateo.platform.core.cache.CacheConstants.OP_REMOVE_BY_PATTERN;
import static com.crateo.platform.core.cache.CacheConstants.OP_SET;
import static com.crateo.platform.core.cache.CacheConstants.OP_SET_IF_GENERATION;
import static com.crateo.platform.core.cache.CacheConstants.OP_SET_IF_GREATER;
import static com.crateo.platform.core.cache.CacheConstants.REMOVABLE_KEY_PATTERN;
import static com.crateo.platform.core.cache.CacheConstants.SCRIPT_APPLIED;
import static com.crateo.platform.core.cache.CacheConstants.SET_IF_GENERATION_SCRIPT;
import static com.crateo.platform.core.cache.CacheConstants.SET_IF_GREATER_SCRIPT;
import static com.crateo.platform.core.cache.CacheConstants.VALUE_INDEX;

import com.crateo.platform.core.cache.GenerationalRead.Hit;
import com.crateo.platform.core.cache.GenerationalRead.Miss;
import com.crateo.platform.core.cache.GenerationalRead.Unavailable;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code CachingTemplateService} and {@code GenerationalCachingTemplateService} on Redis, as one bean sharing one
 * client. Values are JSON strings written with {@code SET key value PX ttl}, read with {@code GET}, and removed with
 * {@code UNLINK}, which frees memory off Redis's main thread. Pattern removal walks the keyspace with {@code SCAN},
 * never {@code KEYS}, so it never blocks Redis for the other instances.
 *
 * <p>Generations: a {@code GenerationalKey}'s counter lives at {@code <key>:gen}. {@code getWithGeneration} reads
 * value and counter with one {@code MGET}; {@code setIfGeneration} and {@code invalidate} are Lua scripts, so the
 * check-and-write and the bump-and-unlink are each atomic. All O(1).
 *
 * <p>{@code setIfGreater} is a Lua script too, so a counter such as an authorization version only ever rises.
 *
 * <p>Uses the reactive client so each call carries its own {@code timeout}: a call still running after it is
 * cancelled and reported as a {@code QueryTimeoutException}. A synchronous call blocks for the result; an
 * {@code async} one is subscribed and left to Lettuce's I/O threads, so no thread pool is needed.
 *
 * <p>Failures are logged at error on one line with their type and message and no stack, so an outage can't flood the
 * logs. Values are never logged.
 *
 * <p>A plain non-final class, so Spring can proxy it and apply both interfaces' {@code @Validated} constraints,
 * including the key checks; this class doesn't repeat them. {@code @Primary}: a module may register its own
 * implementation of either interface under a distinct bean name and inject it with {@code @Qualifier}, while every
 * injection by type still receives this one.
 */
@Service
@Primary
public class RedisCachingTemplateService implements CachingTemplateService, GenerationalCachingTemplateService {

    private static final Logger log = LoggerFactory.getLogger(RedisCachingTemplateService.class);
    /** Loaded once; Spring sends {@code EVALSHA} and falls back to {@code EVAL} the first time Redis lacks it. */
    private static final RedisScript<Long> SET_IF_GENERATION = RedisScript.of(SET_IF_GENERATION_SCRIPT, Long.class);
    private static final RedisScript<Long> INVALIDATE = RedisScript.of(INVALIDATE_SCRIPT, Long.class);
    private static final RedisScript<Long> SET_IF_GREATER = RedisScript.of(SET_IF_GREATER_SCRIPT, Long.class);

    private final JsonMapper jsonMapper;
    private final ReactiveStringRedisTemplate redis;

    /**
     * Creates the template on {@code redis}, serialising values with {@code jsonMapper}.
     *
     * @param redis      the reactive Redis client
     * @param jsonMapper Spring Boot's Jackson mapper
     */
    public RedisCachingTemplateService(ReactiveStringRedisTemplate redis, JsonMapper jsonMapper) {
        this.redis = redis;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public <T> boolean set(boolean async, T data, String key, Duration ttl, Duration timeout) {
        try {
            String json = jsonMapper.writeValueAsString(data);
            return submit(async, bounded(redis.opsForValue().set(key, json, ttl), timeout), OP_SET, key);
        } catch (RuntimeException e) {
            logFailure(OP_SET, key, e);
            return false;
        }
    }

    @Override
    public boolean setIfGreater(long value, String key, Duration ttl, Duration timeout) {
        List<String> args = List.of(String.valueOf(value), String.valueOf(ttl.toMillis()));
        Mono<Boolean> write = bounded(redis.execute(SET_IF_GREATER, List.of(key), args).next(), timeout)
                .thenReturn(true);
        return submit(false, write, OP_SET_IF_GREATER, key);
    }

    @Override
    public <T> Optional<T> get(String key, Class<T> type, Duration timeout) {
        return read(key, json -> jsonMapper.readValue(json, type), timeout);
    }

    @Override
    public <T> Optional<T> get(String key, TypeReference<T> type, Duration timeout) {
        return read(key, json -> jsonMapper.readValue(json, type), timeout);
    }

    @Override
    public boolean remove(boolean async, String key, Duration timeout) {
        return submit(async, bounded(redis.unlink(key), timeout).thenReturn(true), OP_REMOVE, key);
    }

    @Override
    public boolean removeByPattern(boolean async, String pattern, Duration timeout) {
        Mono<Boolean> removal = bounded(unlinkMatching(pattern), timeout)
                .doOnNext(removed -> log.info("Cache removeByPattern removed {} keys matching {}", removed, pattern))
                .thenReturn(true);
        return submit(async, removal, OP_REMOVE_BY_PATTERN, pattern);
    }

    @Override
    public <T> GenerationalRead<T> getWithGeneration(GenerationalKey key, Class<T> type, Duration timeout) {
        return readWithGeneration(key.value(), timeout, json -> jsonMapper.readValue(json, type));
    }

    @Override
    public <T> GenerationalRead<T> getWithGeneration(GenerationalKey key, TypeReference<T> type, Duration timeout) {
        return readWithGeneration(key.value(), timeout, json -> jsonMapper.readValue(json, type));
    }

    @Override
    public <T> boolean setIfGeneration(
            boolean async,
            T data,
            GenerationalKey key,
            long generation,
            Duration ttl,
            Duration timeout
    ) {
        String value = key.value();
        try {
            String json = jsonMapper.writeValueAsString(data);
            List<String> args = List.of(String.valueOf(generation), json, String.valueOf(ttl.toMillis()));
            Mono<Boolean> write = bounded(runScript(SET_IF_GENERATION, value, args), timeout)
                    .map(applied -> applied == SCRIPT_APPLIED)
                    .doOnNext(stored -> logIfRefused(stored, value, generation));
            return submit(async, write, OP_SET_IF_GENERATION, value);
        } catch (RuntimeException e) {
            logFailure(OP_SET_IF_GENERATION, value, e);
            return false;
        }
    }

    @Override
    public boolean invalidate(GenerationalKey key, Duration generationTtl, Duration timeout) {
        List<String> args = List.of(String.valueOf(generationTtl.toMillis()));
        Mono<Boolean> invalidation = bounded(runScript(INVALIDATE, key.value(), args), timeout).thenReturn(true);
        return submit(false, invalidation, OP_INVALIDATE, key.value());
    }

    /**
     * Runs the write or removal {@code call}. Synchronously, waits and returns its outcome, a failure logged and
     * {@code false}. With {@code async}, subscribes without waiting and returns {@code true}; a later failure is
     * logged.
     *
     * @param async     {@code true} to return without waiting
     * @param call      the bounded Redis call, emitting {@code true} on success
     * @param operation the operation, for the log
     * @param key       the key or pattern, for the log
     * @return the outcome, or {@code true} once sent when {@code async}
     */
    private boolean submit(boolean async, Mono<Boolean> call, String operation, String key) {
        if (async) {
            call.doOnError(e -> logFailure(operation, key, e)).onErrorComplete().subscribe();
            return true;
        }
        try {
            return Boolean.TRUE.equals(call.block());
        } catch (RuntimeException e) {
            logFailure(operation, key, e);
            return false;
        }
    }

    /**
     * Reads the JSON under {@code key} within {@code timeout} and converts it with {@code parser}; a missing key, a
     * JSON {@code null}, or any failure is empty, the failure logged.
     *
     * @param key     the key
     * @param parser  converts the stored JSON to the value; null for a JSON {@code null}
     * @param timeout how long to wait for the store
     * @param <T>     the value type
     * @return the value, or empty
     */
    private <T> Optional<T> read(String key, Function<String, @Nullable T> parser, Duration timeout) {
        try {
            return bounded(redis.opsForValue().get(key), timeout).blockOptional().map(parser);
        } catch (RuntimeException e) {
            logFailure(OP_GET, key, e);
            return Optional.empty();
        }
    }

    /**
     * Reads the value under {@code key} and its generation counter with one {@code MGET}. A value is parsed with
     * {@code parser}; an absent or unreadable one is a {@code Miss} carrying the generation. A store failure, or a
     * counter that isn't a number, is {@code Unavailable}, since no write-back could be guarded then. Failures are
     * logged.
     *
     * @param key     the key
     * @param parser  converts the stored JSON to the value; null for a JSON {@code null}
     * @param timeout how long to wait for the store
     * @param <T>     the value type
     * @return the read
     */
    private <T> GenerationalRead<T> readWithGeneration(
            String key,
            Duration timeout,
            Function<String, @Nullable T> parser
    ) {
        try {
            List<String> keys = List.of(key, generationKey(key));
            List<@Nullable String> reply = bounded(redis.opsForValue().multiGet(keys), timeout)
                    .blockOptional()
                    .orElseThrow();
            long generation = entry(reply, GENERATION_INDEX).map(Long::parseLong).orElse(NO_GENERATION);
            return entry(reply, VALUE_INDEX)
                    .flatMap(json -> parse(key, json, parser))
                    .<GenerationalRead<T>>map(Hit::new)
                    .orElseGet(() -> new Miss<>(generation));
        } catch (RuntimeException e) {
            logFailure(OP_GET_WITH_GENERATION, key, e);
            return new Unavailable<>();
        }
    }

    /**
     * Parses {@code json} with {@code parser}; a JSON {@code null} is empty, and a value that can't be read is logged
     * and empty, so the caller reloads it and overwrites it.
     *
     * @param key    the key it was read from, for the log
     * @param json   the stored JSON
     * @param parser converts the JSON to the value; null for a JSON {@code null}
     * @param <T>    the value type
     * @return the value, or empty
     */
    private static <T> Optional<T> parse(String key, String json, Function<String, @Nullable T> parser) {
        try {
            return Optional.ofNullable(parser.apply(json));
        } catch (RuntimeException e) {
            logFailure(OP_GET_WITH_GENERATION, key, e);
            return Optional.empty();
        }
    }

    /**
     * Returns the {@code MGET} reply's element at {@code index}, which Redis leaves null for a missing key.
     *
     * @param reply the reply, with a null element per missing key
     * @param index the element's position
     * @return the element, or empty when its key was missing
     */
    private static Optional<String> entry(List<@Nullable String> reply, int index) {
        return Optional.ofNullable(reply.get(index));
    }

    /**
     * Runs {@code script} on {@code key} and its generation counter ({@code KEYS[1]} and {@code KEYS[2]}).
     *
     * @param script the script
     * @param key    the value's key
     * @param args   the script's {@code ARGV}
     * @return the script's reply
     */
    private Mono<Long> runScript(RedisScript<Long> script, String key, List<String> args) {
        return redis.execute(script, List.of(key, generationKey(key)), args).next();
    }

    /**
     * Logs at info a write-back refused because {@code key} was invalidated after it was read, which is how the
     * generation check keeps stale data out, not a failure.
     *
     * @param stored     whether the script stored the value
     * @param key        the key
     * @param generation the generation the write-back expected
     */
    private static void logIfRefused(boolean stored, String key, long generation) {
        if (!stored) {
            log.info("Cache {} skipped for {}: invalidated since generation {}", OP_SET_IF_GENERATION, key, generation);
        }
    }

    /**
     * Returns the key of {@code key}'s generation counter.
     *
     * @param key the value's key
     * @return the counter's key
     */
    private static String generationKey(String key) {
        return String.format(CACHE_GENERATION_KEY_FORMAT, key);
    }

    /**
     * Streams every key matching {@code pattern} with {@code SCAN}, skips generational keys and their counters
     * (any key failing {@code CACHE_PATTERN_REGEX}), and unlinks the rest in batches of
     * {@code CACHE_SCAN_BATCH_SIZE}, one batch at a time, so neither call blocks Redis. Skipping matters: a deleted
     * counter resets the generation, which would let a write-back from before an {@code invalidate} through. O(n) in
     * the keyspace, O(batch) memory.
     *
     * @param pattern the glob pattern
     * @return how many keys were removed, once the walk completes
     */
    private Mono<Long> unlinkMatching(String pattern) {
        ScanOptions options = ScanOptions.scanOptions().match(pattern).count(CACHE_SCAN_BATCH_SIZE).build();
        return redis.scan(options)
                .filter(key -> REMOVABLE_KEY_PATTERN.matcher(key).matches())
                .buffer(CACHE_SCAN_BATCH_SIZE)
                .concatMap(batch -> redis.unlink(batch.toArray(String[]::new)))
                .reduce(NO_KEYS_REMOVED, Long::sum);
    }

    /**
     * Cancels {@code call} if it hasn't completed within {@code timeout}, reporting that as a
     * {@code QueryTimeoutException} like any other Redis failure.
     *
     * @param call    the Redis call
     * @param timeout how long to wait
     * @param <T>     the call's result type
     * @return the bounded call
     */
    private static <T> Mono<T> bounded(Mono<T> call, Duration timeout) {
        return call.timeout(timeout)
                .onErrorMap(TimeoutException.class,
                        e -> new QueryTimeoutException(String.format(MSG_CACHE_TIMEOUT, timeout), e));
    }

    /**
     * Logs a failed {@code operation} on {@code key} at error, on one line with {@code e}'s simple class name and
     * message and no stack, so an outage can't flood the logs. Both are read through suppliers, so they are fetched
     * only when error logging is on.
     *
     * @param operation the operation that failed
     * @param key       the key or pattern it was for
     * @param e         the failure
     */
    private static void logFailure(String operation, String key, Throwable e) {
        log.atError()
                .setMessage("Cache {} failed for {}: {}: {}")
                .addArgument(operation)
                .addArgument(key)
                .addArgument(() -> e.getClass().getSimpleName())
                .addArgument(e::getMessage)
                .log();
    }
}
