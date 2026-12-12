package com.crateo.platform.core.cache;

import static com.crateo.platform.core.cache.CacheConstants.CACHE_KEY_FORMAT;
import static com.crateo.platform.core.cache.CacheConstants.CACHE_KEY_PREFIX;
import static com.crateo.platform.core.cache.CacheConstants.CACHE_KEY_REGEX;
import static com.crateo.platform.core.cache.CacheConstants.CACHE_PATTERN_REGEX;
import static com.crateo.platform.core.cache.CacheConstants.MIN_CACHE_TIMEOUT_MILLIS;
import static com.crateo.platform.core.cache.CacheConstants.MIN_CACHE_TTL_SECONDS;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Duration;
import java.util.Optional;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.validation.annotation.Validated;
import tools.jackson.core.type.TypeReference;

/**
 * Key-value storage with a TTL and a per-call {@code timeout}, for values only their writer stores:
 * write-through values, values that never change, and values where staleness until the TTL is accepted. Values are
 * JSON; keys start with {@code crateo:}, added by {@code getKey}. When readers also write back (read-through), use
 * {@code GenerationalCachingTemplateService}: a key belongs to one of the two, so these methods refuse keys with a
 * {@code cache} segment.
 *
 * <p>Failures never throw: they are logged and returned as {@code false} or empty. Only invalid arguments throw
 * {@code ConstraintViolationException}. Calls block; {@code async} writes return once sent.
 *
 * <p>Only {@code removeByPattern} takes a glob ({@code * ? [ ]}); every other key refuses one. It skips generational
 * keys and their counters, even under a broad pattern such as {@code crateo:auth:*}.
 */
@Validated
public interface CachingTemplateService {

    /**
     * Builds the full key for {@code key}: {@code CACHE_KEY_PREFIX} followed by {@code key}, e.g.
     * {@code auth:av:<userId>} becomes {@code crateo:auth:av:<userId>}. Pass {@code key} without the prefix: it is
     * always added, so a key that already has it comes back with it twice. This service refuses a key with a
     * {@code cache} segment (build those with {@code GenerationalCachingTemplateService.getGenerationalKey}) or a glob
     * character.
     *
     * @param key the key without the prefix
     * @return the namespaced key
     * @throws ConstraintViolationException when {@code key} is blank
     */
    default String getKey(@NotBlank String key) {
        return String.format(CACHE_KEY_FORMAT, CACHE_KEY_PREFIX, key);
    }

    /**
     * {@code set} with {@code async} {@code false}: waits for the store, so {@code true} means stored.
     */
    default <T> boolean set(
            @NotNull T data,
            @NotBlank @Pattern(regexp = CACHE_KEY_REGEX) String key,
            @NotNull @DurationMin(seconds = MIN_CACHE_TTL_SECONDS) Duration ttl,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    ) {
        return set(false, data, key, ttl, timeout);
    }

    /**
     * Stores {@code data} as JSON under {@code key} for {@code ttl}, replacing any value already there.
     *
     * @param async   {@code true} returns once the write is sent, without waiting for the store
     * @param data    the value to store
     * @param key     the key, matching {@code CACHE_KEY_REGEX}: the prefix, no {@code cache} segment, no glob
     * @param ttl     how long the value lives, at least {@code MIN_CACHE_TTL_SECONDS}
     * @param timeout how long to wait for the store, at least {@code MIN_CACHE_TIMEOUT_MILLIS}
     * @param <T>     the value type
     * @return {@code true} when stored (or, with {@code async}, sent); {@code false} when serialising failed, or
     *         without {@code async} when the store failed or {@code timeout} ended
     * @throws ConstraintViolationException when an argument is null, {@code key} is blank or outside the prefix, or
     *                                      {@code ttl} or {@code timeout} is under its floor
     */
    <T> boolean set(
            boolean async,
            @NotNull T data,
            @NotBlank @Pattern(regexp = CACHE_KEY_REGEX) String key,
            @NotNull @DurationMin(seconds = MIN_CACHE_TTL_SECONDS) Duration ttl,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    );

    /**
     * Stores the number {@code value} under {@code key} for {@code ttl}, unless {@code key} already holds a number at
     * least as large, which is then kept with its own TTL. Check and write are one atomic step, so concurrent writers
     * can only raise the value: a lower one arriving last never replaces a higher one. For counters that must never go
     * back, such as an authorization version. The value is stored as a plain number, readable with {@code get} as
     * {@code Long}. Waits for the store.
     *
     * @param value   the number to store
     * @param key     the key, matching {@code CACHE_KEY_REGEX}: the prefix, no {@code cache} segment, no glob
     * @param ttl     how long a stored value lives, at least {@code MIN_CACHE_TTL_SECONDS}
     * @param timeout how long to wait for the store, at least {@code MIN_CACHE_TIMEOUT_MILLIS}
     * @return {@code true} when {@code key} now holds {@code value} or a larger number; {@code false} when the store
     *         failed or {@code timeout} ended
     * @throws ConstraintViolationException when an argument is null, {@code key} is blank or outside the prefix, or
     *                                      {@code ttl} or {@code timeout} is under its floor
     */
    boolean setIfGreater(
            long value,
            @NotBlank @Pattern(regexp = CACHE_KEY_REGEX) String key,
            @NotNull @DurationMin(seconds = MIN_CACHE_TTL_SECONDS) Duration ttl,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    );

    /**
     * Reads the value under {@code key} as {@code type}, for a type with no type parameters (e.g. {@code Long}, a
     * record).
     *
     * @param key     the key, matching {@code CACHE_KEY_REGEX}: the prefix, no {@code cache} segment, no glob
     * @param type    the value's class
     * @param timeout how long to wait for the store, at least {@code MIN_CACHE_TIMEOUT_MILLIS}
     * @param <T>     the value type
     * @return the value, or empty when absent, expired, unreadable as {@code type}, the store failed or
     *         {@code timeout} ended
     * @throws ConstraintViolationException when an argument is null, {@code key} is blank or outside the prefix, or
     *                                      {@code timeout} is under its floor
     */
    <T> Optional<T> get(
            @NotBlank @Pattern(regexp = CACHE_KEY_REGEX) String key,
            @NotNull Class<T> type,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    );

    /**
     * {@code get} with a {@code Class}, for a generic {@code type} (e.g. {@code Map<UUID, Map<String, Role>>}), which a
     * {@code Class} can't express: {@code Map.class} would read back string keys and untyped values.
     *
     * @param type the value's full generic type
     */
    <T> Optional<T> get(
            @NotBlank @Pattern(regexp = CACHE_KEY_REGEX) String key,
            @NotNull TypeReference<T> type,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    );

    /**
     * {@code remove} with {@code async} {@code false}: waits for the store, so {@code true} means the key is gone.
     */
    default boolean remove(
            @NotBlank @Pattern(regexp = CACHE_KEY_REGEX) String key,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    ) {
        return remove(false, key, timeout);
    }

    /**
     * Removes the value under {@code key}.
     *
     * @param async   {@code true} returns once the removal is sent, without waiting for the store
     * @param key     the key, matching {@code CACHE_KEY_REGEX}: the prefix, no {@code cache} segment, no glob
     * @param timeout how long to wait for the store, at least {@code MIN_CACHE_TIMEOUT_MILLIS}
     * @return {@code true} when the key no longer exists (removed now, or already absent) or, with {@code async}, the
     *         removal was sent; {@code false} without {@code async} when the store failed or {@code timeout} ended
     * @throws ConstraintViolationException when an argument is null, {@code key} is blank or outside the prefix, or
     *                                      {@code timeout} is under its floor
     */
    boolean remove(
            boolean async,
            @NotBlank @Pattern(regexp = CACHE_KEY_REGEX) String key,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    );

    /**
     * {@code removeByPattern} with {@code async} {@code false}: waits for the whole walk, so {@code true} means every
     * match was removed.
     */
    default boolean removeByPattern(
            @NotBlank @Pattern(regexp = CACHE_PATTERN_REGEX) String pattern,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    ) {
        return removeByPattern(false, pattern, timeout);
    }

    /**
     * Removes every key matching the glob {@code pattern} (e.g. {@code crateo:auth:access:*}), walking the keyspace
     * in batches without blocking the store. O(n) in the whole keyspace: for occasional invalidation, never per
     * request. {@code timeout} bounds the whole walk, so pass seconds, not milliseconds. Prefer a module-scoped
     * pattern, since {@code crateo:*} would also remove rate limits and authorization versions. Generational keys
     * ({@code crateo:<module>:cache:...}) and their counters are skipped, even when the pattern matches them:
     * deleting a counter would undo an {@code invalidate}.
     *
     * @param async   {@code true} returns once the removal is started, without waiting for it to finish
     * @param pattern the glob pattern, matching {@code CACHE_PATTERN_REGEX}: the prefix, no {@code cache} segment
     * @param timeout how long the whole removal may take, at least {@code MIN_CACHE_TIMEOUT_MILLIS}
     * @return {@code true} when every match was removed or, with {@code async}, the removal was started;
     *         {@code false} without {@code async} when the store failed or {@code timeout} ended (some matches may
     *         already be gone)
     * @throws ConstraintViolationException when an argument is null, {@code pattern} is blank or outside the prefix,
     *                                      or {@code timeout} is under its floor
     */
    boolean removeByPattern(
            boolean async,
            @NotBlank @Pattern(regexp = CACHE_PATTERN_REGEX) String pattern,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    );
}
