package com.crateo.platform.core.cache;

import static com.crateo.platform.core.cache.CacheConstants.FIELD_GENERATION;
import static com.crateo.platform.core.cache.CacheConstants.FIELD_VALUE;
import static com.crateo.platform.core.cache.CacheConstants.NO_GENERATION;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * What {@code GenerationalCachingTemplateService.getWithGeneration} found, so a read-through cache can write back
 * without overwriting a newer invalidation:
 * <ul>
 *   <li>{@code Hit}: the cached value; use it.</li>
 *   <li>{@code Miss}: no usable value; load from the source of truth, then write back with
 *       {@code setIfGeneration} and this {@code generation}, which is refused if the key was invalidated
 *       meanwhile.</li>
 *   <li>{@code Unavailable}: the store couldn't answer; load from the source of truth and don't write back, since
 *       there is no generation to guard the write with.</li>
 * </ul>
 *
 * <p>{@code T} is unused in this body but used by {@code Hit} and the {@code getWithGeneration} return types: it
 * carries the value's type to {@code case Hit(var value)}, so callers need no cast.
 *
 * @param <T> the value type
 */
@SuppressWarnings("unused")
public sealed interface GenerationalRead<T> {

    /**
     * The cached value.
     *
     * @param value the value
     * @param <T>   the value type
     */
    record Hit<T>(@NotNull T value) implements GenerationalRead<T> {

        /**
         * Checks {@code value}. Bean Validation doesn't run when a record is built, so this check makes sure no
         * invalid {@code Hit} exists.
         *
         * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code value} is null
         */
        public Hit {
            Guards.requireNonNull(value, FIELD_VALUE);
        }
    }

    /**
     * No usable value: absent, expired or unreadable.
     *
     * @param generation the key's generation when it was read; pass it to {@code setIfGeneration}
     * @param <T>        the value type
     */
    record Miss<T>(@PositiveOrZero long generation) implements GenerationalRead<T> {

        /**
         * Checks {@code generation}. Bean Validation doesn't run when a record is built, so this check makes sure no
         * invalid {@code Miss} exists.
         *
         * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code generation} is negative
         */
        public Miss {
            Guards.requireAtLeast(generation, NO_GENERATION, FIELD_GENERATION);
        }
    }

    /**
     * The store failed or didn't answer within the timeout.
     *
     * @param <T> the value type
     */
    record Unavailable<T>() implements GenerationalRead<T> {
    }
}
