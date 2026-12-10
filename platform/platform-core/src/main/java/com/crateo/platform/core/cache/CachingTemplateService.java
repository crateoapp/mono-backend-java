package com.crateo.platform.core.cache;

import static com.crateo.platform.core.cache.CacheConstants.CACHE_KEY_FORMAT;
import static com.crateo.platform.core.cache.CacheConstants.CACHE_KEY_PREFIX;
import static com.crateo.platform.core.cache.CacheConstants.CACHE_KEY_REGEX;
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
 * Key-value storage with an expiry and a per-call {@code timeout}, for caching and other Redis operations. Values are
 * JSON; every key and pattern starts with {@code CACHE_KEY_PREFIX} ({@code crateo:<module>:...}), which
 * {@code getKey} adds.
 *
 * <p>Never throws on a failure (store down, {@code timeout} ended, unreadable value): it logs, then returns
 * {@code false} or empty, which callers treat as a miss. Calls block, so never use them on an event-loop thread.
 * {@code @Validated}: only invalid arguments, a key outside the prefix included, throw
 * {@code ConstraintViolationException}.
 *
 * <p>Writes and removals are synchronous by default; with {@code async} they return {@code true} once sent and finish
 * in the background (failures still logged), so a read right after may not see them yet.
 */
@Validated
public interface CachingTemplateService {

    /**
     * Builds the full key for {@code key}: {@code CACHE_KEY_PREFIX} followed by {@code key}, e.g.
     * {@code auth:av:<userId>} becomes {@code crateo:auth:av:<userId>}. Pass {@code key} without the prefix: it is
     * always added, so a key that already has it comes back with it twice.
     *
     * @param key the key without the prefix
     * @return the namespaced key
     * @throws ConstraintViolationException when {@code key} is blank
     */
    default String getKey(@NotBlank String key) {
        return String.format(CACHE_KEY_FORMAT, CACHE_KEY_PREFIX, key);
    }

    /**
     * Stores {@code data} synchronously: {@code set} with {@code async} {@code false}.
     *
     * @param data    the value to store
     * @param key     the key, starting with {@code CACHE_KEY_PREFIX}
     * @param ttl     how long the value lives, at least {@code MIN_CACHE_TTL_SECONDS}
     * @param timeout how long to wait for the store, at least {@code MIN_CACHE_TIMEOUT_MILLIS}
     * @param <T>     the value type
     * @return {@code true} when stored, {@code false} on any failure
     * @throws ConstraintViolationException when an argument is null, {@code key} is blank or outside the prefix, or
     *                                      {@code ttl} or {@code timeout} is under its floor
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
     * @param key     the key, starting with {@code CACHE_KEY_PREFIX}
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
     * Reads the value under {@code key} as {@code type}, for a type with no type parameters (e.g. {@code Long}, a
     * record).
     *
     * @param key     the key, starting with {@code CACHE_KEY_PREFIX}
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
     * Reads the value under {@code key} as the generic {@code type} (e.g. {@code Map<UUID, Map<String, Role>>}), which
     * a {@code Class} can't express: {@code Map.class} would read back string keys and untyped values.
     *
     * @param key     the key, starting with {@code CACHE_KEY_PREFIX}
     * @param type    the value's full generic type
     * @param timeout how long to wait for the store, at least {@code MIN_CACHE_TIMEOUT_MILLIS}
     * @param <T>     the value type
     * @return the value, or empty when absent, expired, unreadable as {@code type}, the store failed or
     *         {@code timeout} ended
     * @throws ConstraintViolationException when an argument is null, {@code key} is blank or outside the prefix, or
     *                                      {@code timeout} is under its floor
     */
    <T> Optional<T> get(
            @NotBlank @Pattern(regexp = CACHE_KEY_REGEX) String key,
            @NotNull TypeReference<T> type,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    );

    /**
     * Removes {@code key} synchronously: {@code remove} with {@code async} {@code false}.
     *
     * @param key     the key, starting with {@code CACHE_KEY_PREFIX}
     * @param timeout how long to wait for the store, at least {@code MIN_CACHE_TIMEOUT_MILLIS}
     * @return {@code true} when the key no longer exists, {@code false} on any failure
     * @throws ConstraintViolationException when an argument is null, {@code key} is blank or outside the prefix, or
     *                                      {@code timeout} is under its floor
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
     * @param key     the key, starting with {@code CACHE_KEY_PREFIX}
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
     * Removes every key matching {@code pattern} synchronously: {@code removeByPattern} with {@code async}
     * {@code false}.
     *
     * @param pattern the glob pattern, starting with {@code CACHE_KEY_PREFIX}
     * @param timeout how long the whole removal may take, at least {@code MIN_CACHE_TIMEOUT_MILLIS}
     * @return {@code true} when every match was removed, {@code false} on any failure
     * @throws ConstraintViolationException when an argument is null, {@code pattern} is blank or outside the prefix,
     *                                      or {@code timeout} is under its floor
     */
    default boolean removeByPattern(
            @NotBlank @Pattern(regexp = CACHE_KEY_REGEX) String pattern,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    ) {
        return removeByPattern(false, pattern, timeout);
    }

    /**
     * Removes every key matching the glob {@code pattern} (e.g. {@code crateo:auth:access:*}), walking the keyspace
     * in batches without blocking the store. O(n) in the whole keyspace: for occasional invalidation, never per
     * request. {@code timeout} bounds the whole walk, so pass seconds, not milliseconds. Prefer a module-scoped
     * pattern, since {@code crateo:*} would also remove rate limits and authorization versions.
     *
     * @param async   {@code true} returns once the removal is started, without waiting for it to finish
     * @param pattern the glob pattern, starting with {@code CACHE_KEY_PREFIX}
     * @param timeout how long the whole removal may take, at least {@code MIN_CACHE_TIMEOUT_MILLIS}
     * @return {@code true} when every match was removed or, with {@code async}, the removal was started;
     *         {@code false} without {@code async} when the store failed or {@code timeout} ended (some matches may
     *         already be gone)
     * @throws ConstraintViolationException when an argument is null, {@code pattern} is blank or outside the prefix,
     *                                      or {@code timeout} is under its floor
     */
    boolean removeByPattern(
            boolean async,
            @NotBlank @Pattern(regexp = CACHE_KEY_REGEX) String pattern,
            @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS) Duration timeout
    );
}
