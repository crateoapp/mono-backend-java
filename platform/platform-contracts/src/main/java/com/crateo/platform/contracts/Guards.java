package com.crateo.platform.contracts;

import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_INVALID_FORMAT;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;

/**
 * Precondition checks for contract types. Every failure throws {@link CrateoException} with
 * {@code COMMON_VALIDATION_FAILED}, so the web layer maps it to {@code 400 Bad Request}.
 */
public final class Guards {

    /**
     * Prevents instantiation of this utility class.
     */
    private Guards() {
    }

    /**
     * Checks that {@code value} is not null.
     *
     * @param value the value to check
     * @param name  the field name used in the error message
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code value} is null
     */
    public static void requireNonNull(@Nullable Object value, String name) {
        if (Objects.isNull(value)) {
            throw invalid(String.format(MSG_REQUIRED, name));
        }
    }

    /**
     * Checks that {@code value} is not blank.
     *
     * @param value the string to check
     * @param name  the field name used in the error message
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code value} is null, empty or whitespace
     */
    public static void requireNotBlank(@Nullable String value, String name) {
        if (StringUtils.isBlank(value)) {
            throw invalid(String.format(MSG_BLANK, name));
        }
    }

    /**
     * Checks that {@code value} is at least {@code min}.
     *
     * @param value the number to check
     * @param min   the inclusive lower bound
     * @param name  the field name used in the error message
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code value} is below {@code min}
     */
    public static void requireAtLeast(long value, long min, String name) {
        if (value < min) {
            throw invalid(String.format(MSG_AT_LEAST, name, min, value));
        }
    }

    /**
     * Checks that {@code value} lies between {@code min} and {@code max}, both inclusive.
     *
     * @param value the number to check
     * @param min   the inclusive lower bound
     * @param max   the inclusive upper bound
     * @param name  the field name used in the error message
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code value} is outside the range
     */
    public static void requireBetween(long value, long min, long max, String name) {
        if (value < min || value > max) {
            throw invalid(String.format(MSG_BETWEEN, name, min, max, value));
        }
    }

    /**
     * Checks that {@code value} is no longer than {@code maxLength} characters.
     *
     * @param value     the string to check
     * @param maxLength the inclusive maximum length
     * @param name      the field name used in the error message
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code value} is too long
     */
    public static void requireMaxLength(String value, int maxLength, String name) {
        if (value.length() > maxLength) {
            throw invalid(String.format(MSG_MAX_LENGTH, name, maxLength, value.length()));
        }
    }

    /**
     * Checks that the whole of {@code value} matches {@code pattern}. The value itself is not echoed
     * in the message, in case it carries user data.
     *
     * @param value   the string to check
     * @param pattern the pattern the whole string must match
     * @param name    the field name used in the error message
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code value} does not match
     */
    public static void requireMatches(String value, Pattern pattern, String name) {
        if (!pattern.matcher(value).matches()) {
            throw invalid(String.format(MSG_INVALID_FORMAT, name));
        }
    }

    /**
     * Checks that no two of {@code values} share a key. O(n) with a set.
     *
     * @param values        the values to check
     * @param keyOf         reads the key of a value
     * @param messageFormat the detail, with one {@code %s} for the first repeated key
     * @param <T>           the value type
     * @param <K>           the key type
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a key is repeated
     */
    public static <T, K> void requireDistinct(Collection<T> values, Function<T, K> keyOf, String messageFormat) {
        Set<K> seen = new HashSet<>();
        for (T value : values) {
            K key = keyOf.apply(value);
            if (!seen.add(key)) {
                throw invalid(String.format(messageFormat, key));
            }
        }
    }

    /**
     * Builds the validation exception thrown by every guard.
     *
     * @param detail the human-readable failure detail
     * @return a {@link CrateoException} with {@code COMMON_VALIDATION_FAILED}
     */
    private static CrateoException invalid(String detail) {
        return new CrateoException(CommonErrorCode.VALIDATION_FAILED, detail);
    }
}
