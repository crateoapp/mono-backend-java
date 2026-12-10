package com.crateo.platform.core.cache;

import static com.crateo.platform.core.cache.CacheConstants.CACHE_KEY_PREFIX;
import static com.crateo.platform.core.cache.CacheConstants.GENERATIONAL_KEY_FORMAT;
import static com.crateo.platform.core.cache.CacheConstants.GENERATIONAL_SEGMENT;
import static com.crateo.platform.core.cache.CacheConstants.MIN_CACHE_TIMEOUT_MILLIS;
import static com.crateo.platform.core.cache.CacheConstants.MIN_CACHE_TTL_SECONDS;

import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.validation.annotation.Validated;
import tools.jackson.core.type.TypeReference;

/**
 * Read-through caching that never writes stale data back: each {@code GenerationalKey}
 * ({@code crateo:<module>:cache:<key>}) has a generation counter, bumped by {@code invalidate}, and a write-back is
 * stored only while the generation it read is unchanged. Use it when readers write to the cache (miss, load, write
 * back); use {@code CachingTemplateService} when only the writer does. A key belongs to one of the two, enforced by
 * the key types and regexes.
 *
 * <p>Failures never throw: they are logged and returned as {@code false} or {@code Unavailable}. Only invalid
 * arguments throw {@code ConstraintViolationException}. Calls block; an {@code async} write-back returns once sent.
 * Only {@code invalidate} creates a counter, kept for its {@code generationTtl}.
 */
@Validated
public interface GenerationalCachingTemplateService {

    /**
     * Builds the key for this service: {@code CACHE_KEY_PREFIX}, {@code module}, the {@code cache} segment, then
     * {@code key}, e.g. {@code auth} and {@code access:<userId>} become {@code crateo:auth:cache:access:<userId>}.
     *
     * @param module the owning module, without colons
     * @param key    the key within the module's cache
     * @return the key
     * @throws ConstraintViolationException when an argument is blank
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when {@code module} has a colon,
     *                                      either has a glob character, or {@code key}'s last segment is {@code gen}
     */
    default GenerationalKey getGenerationalKey(@NotBlank String module, @NotBlank String key) {
        return new GenerationalKey(
                String.format(GENERATIONAL_KEY_FORMAT, CACHE_KEY_PREFIX, module, GENERATIONAL_SEGMENT, key));
    }

    /**
     * Reads the value under {@code key} as {@code type} together with the key's generation, in one round trip (see
     * {@code GenerationalRead}). For a type with no type parameters (e.g. {@code Long}, a record).
     *
     * @param key     the key, from {@code getGenerationalKey}
     * @param type    the value's class
     * @param timeout how long to wait for the store, at least {@code MIN_CACHE_TIMEOUT_MILLIS}
     * @param <T>     the value type
     * @return {@code Hit} with the value; {@code Miss} with the generation when the value is absent, expired or
     *         unreadable as {@code type}; {@code Unavailable} when the store failed or {@code timeout} ended
     * @throws ConstraintViolationException when an argument is null or {@code timeout} is under its floor
     */
    <T> GenerationalRead<T> getWithGeneration(
            @NotNull GenerationalKey key,
            @NotNull Class<T> type,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    );

    /**
     * {@code getWithGeneration} with a {@code Class}, for a generic {@code type} (e.g.
     * {@code Map<UUID, Map<String, Role>>}), which a {@code Class} can't express.
     *
     * @param type the value's full generic type
     */
    <T> GenerationalRead<T> getWithGeneration(
            @NotNull GenerationalKey key,
            @NotNull TypeReference<T> type,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    );

    /**
     * {@code setIfGeneration} with {@code async} {@code false}: waits for the store, so {@code false} also tells the
     * caller the key was invalidated since the read.
     */
    default <T> boolean setIfGeneration(
            @NotNull T data,
            @NotNull GenerationalKey key,
            @PositiveOrZero long generation,
            @NotNull @DurationMin(seconds = MIN_CACHE_TTL_SECONDS) Duration ttl,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    ) {
        return setIfGeneration(false, data, key, generation, ttl, timeout);
    }

    /**
     * Stores {@code data} as JSON under {@code key} for {@code ttl}, only while the key's generation is still
     * {@code generation}: one atomic script, so a value loaded before an {@code invalidate} can never overwrite it.
     *
     * @param async      {@code true} returns once the write is sent, without waiting for the store
     * @param data       the value to store
     * @param key        the key, from {@code getGenerationalKey}
     * @param generation the generation {@code getWithGeneration} returned in its {@code Miss}
     * @param ttl        how long the value lives, at least {@code MIN_CACHE_TTL_SECONDS}
     * @param timeout    how long to wait for the store, at least {@code MIN_CACHE_TIMEOUT_MILLIS}
     * @param <T>        the value type
     * @return {@code true} when stored (or, with {@code async}, sent); {@code false} when serialising failed, or
     *         without {@code async} when the key was invalidated since the read, the store failed or {@code timeout}
     *         ended
     * @throws ConstraintViolationException when an argument is null, {@code generation} is negative, or {@code ttl}
     *                                      or {@code timeout} is under its floor
     */
    <T> boolean setIfGeneration(
            boolean async,
            @NotNull T data,
            @NotNull GenerationalKey key,
            @PositiveOrZero long generation,
            @NotNull @DurationMin(seconds = MIN_CACHE_TTL_SECONDS) Duration ttl,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    );

    /**
     * Invalidates {@code key}: bumps its generation and unlinks the value, atomically, so the next read misses and any
     * write-back from a read that started earlier is refused. O(1). Synchronous only, so the caller knows whether it
     * took effect. Call it after the source of truth has committed the change.
     *
     * @param key           the key, from {@code getGenerationalKey}
     * @param generationTtl how long the generation counter is kept; at least the longest {@code ttl} values under
     *                      {@code key} are written with, so the counter outlives every read that could write back
     * @param timeout       how long to wait for the store, at least {@code MIN_CACHE_TIMEOUT_MILLIS}
     * @return {@code true} when invalidated; {@code false} when the store failed or {@code timeout} ended, in which
     *         case a cached value may live until its TTL ends
     * @throws ConstraintViolationException when an argument is null, or {@code generationTtl} or {@code timeout} is
     *                                      under its floor
     */
    boolean invalidate(
            @NotNull GenerationalKey key,
            @NotNull @DurationMin(seconds = MIN_CACHE_TTL_SECONDS) Duration generationTtl,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    );
}
