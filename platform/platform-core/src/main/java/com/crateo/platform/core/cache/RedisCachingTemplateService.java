package com.crateo.platform.core.cache;

import static com.crateo.platform.core.cache.CacheConstants.CACHE_KEY_PREFIX;
import static com.crateo.platform.core.cache.CacheConstants.CACHE_SCAN_BATCH_SIZE;
import static com.crateo.platform.core.cache.CacheConstants.MSG_CACHE_TIMEOUT;
import static com.crateo.platform.core.cache.CacheConstants.NO_KEYS_REMOVED;
import static com.crateo.platform.core.cache.CacheConstants.OP_GET;
import static com.crateo.platform.core.cache.CacheConstants.OP_REMOVE;
import static com.crateo.platform.core.cache.CacheConstants.OP_REMOVE_BY_PATTERN;
import static com.crateo.platform.core.cache.CacheConstants.OP_SET;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code CachingTemplateService} on Redis: values are JSON strings written with {@code SET key value PX ttl}, read
 * with {@code GET}, and removed with {@code UNLINK}, which frees memory off Redis's main thread. Pattern removal walks
 * the keyspace with {@code SCAN}, never {@code KEYS}, so it never blocks Redis for the other instances.
 *
 * <p>Uses the reactive client so each call carries its own {@code timeout}: a call still running after it is
 * cancelled and reported as a {@code QueryTimeoutException}. A synchronous call blocks for the result; an
 * {@code async} one is subscribed and left to Lettuce's I/O threads, so no thread pool is needed.
 *
 * <p>Every failure is caught, logged at error and reported as a miss. A store failure (a {@code DataAccessException},
 * timeouts included) is logged on one line, so an outage can't flood the logs with stack traces; anything else (a JSON
 * failure) is logged with its stack. Values are never logged.
 *
 * <p>A plain non-final class, so Spring can proxy it and apply the interface's {@code @Validated} constraints.
 * {@code @Primary}: a module may register its own {@code CachingTemplateService} under a distinct bean name and inject
 * it with {@code @Qualifier}, while every injection by type still receives this one.
 */
@Service
@Primary
public class RedisCachingTemplateService implements CachingTemplateService {

    private static final Logger log = LoggerFactory.getLogger(RedisCachingTemplateService.class);

    private final ReactiveStringRedisTemplate redis;
    private final JsonMapper jsonMapper;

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
        Optional<String> json = serialise(data, key);
        if (json.isEmpty()) {
            return false;
        }
        return submit(async, bounded(redis.opsForValue().set(key, json.get(), ttl), timeout), OP_SET, key);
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
        if (!StringUtils.startsWith(pattern, CACHE_KEY_PREFIX)) {
            log.error("Cache removeByPattern refused pattern {}: it must start with {}", pattern, CACHE_KEY_PREFIX);
            return false;
        }
        Mono<Boolean> removal = bounded(unlinkMatching(pattern), timeout)
                .doOnNext(removed -> log.info("Cache removeByPattern removed {} keys matching {}", removed, pattern))
                .thenReturn(true);
        return submit(async, removal, OP_REMOVE_BY_PATTERN, pattern);
    }

    /**
     * Serialises {@code data} to JSON on the calling thread, so a failure is reported at once even for an
     * {@code async} write; a failure is logged and empty.
     *
     * @param data the value
     * @param key  the key it is for, for the log
     * @param <T>  the value type
     * @return the JSON, or empty when {@code data} can't be serialised
     */
    private <T> Optional<String> serialise(T data, String key) {
        try {
            return Optional.of(jsonMapper.writeValueAsString(data));
        } catch (RuntimeException e) {
            logFailure(OP_SET, key, e);
            return Optional.empty();
        }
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
     * @param parser  converts the stored JSON to the value
     * @param timeout how long to wait for the store
     * @param <T>     the value type
     * @return the value, or empty
     */
    private <T> Optional<T> read(String key, Function<String, T> parser, Duration timeout) {
        try {
            return bounded(redis.opsForValue().get(key), timeout).blockOptional().map(parser);
        } catch (RuntimeException e) {
            logFailure(OP_GET, key, e);
            return Optional.empty();
        }
    }

    /**
     * Streams every key matching {@code pattern} with {@code SCAN} and unlinks them in batches of
     * {@code CACHE_SCAN_BATCH_SIZE}, one batch at a time, so neither call blocks Redis. O(n) in the keyspace,
     * O(batch) memory.
     *
     * @param pattern the glob pattern
     * @return how many keys were removed, once the walk completes
     */
    private Mono<Long> unlinkMatching(String pattern) {
        ScanOptions options = ScanOptions.scanOptions().match(pattern).count(CACHE_SCAN_BATCH_SIZE).build();
        return redis.scan(options)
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
     * Logs a failed {@code operation} on {@code key} at error: one line for a store failure, so an outage can't flood
     * the logs, and the full stack for anything unexpected. The one-line form describes {@code e} through a supplier,
     * so the text is built only when error logging is on.
     *
     * @param operation the operation that failed
     * @param key       the key or pattern it was for
     * @param e         the failure
     */
    private static void logFailure(String operation, String key, Throwable e) {
        if (e instanceof DataAccessException) {
            log.atError()
                    .setMessage("Cache {} failed for {}: {}")
                    .addArgument(operation)
                    .addArgument(key)
                    .addArgument(e::toString)
                    .log();
            return;
        }
        log.error("Cache {} failed for {}", operation, key, e);
    }
}
