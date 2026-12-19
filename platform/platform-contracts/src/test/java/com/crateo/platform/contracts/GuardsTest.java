package com.crateo.platform.contracts;

import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_INVALID_FORMAT;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.CrateoAssertions.assertValidationFailure;
import static com.crateo.platform.contracts.event.EventConstants.KEBAB_CASE;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code Guards}: each check accepts valid input and otherwise throws
 * {@code COMMON_VALIDATION_FAILED} with the documented detail.
 */
class GuardsTest {

    /** Field name the checks under test put in their messages. */
    private static final String FIELD_VALUE = "value";
    private static final long MIN = 1L;
    private static final long MAX = 3L;
    private static final int MAX_LENGTH = 3;
    private static final String TEXT = "abc";
    private static final String TOO_LONG = "abcd";
    private static final String KEBAB = "invoice-issued";
    private static final String NOT_KEBAB = "Invoice_Issued";
    private static final String REPEATED_FORMAT = "%s is repeated";
    private static final String FIRST_REPEATED = "a";
    private static final String SECOND_REPEATED = "b";

    /**
     * Verifies {@code requireNonNull} accepts a non-null value.
     */
    @Test
    void requireNonNullAcceptsValue() {
        assertThatNoException().isThrownBy(() -> Guards.requireNonNull(TEXT, FIELD_VALUE));
    }

    /**
     * Verifies {@code requireNonNull} rejects {@code null} with {@code MSG_REQUIRED}.
     */
    @Test
    void requireNonNullRejectsNull() {
        assertValidationFailure(() -> Guards.requireNonNull(null, FIELD_VALUE),
                String.format(MSG_REQUIRED, FIELD_VALUE));
    }

    /**
     * Verifies {@code requireNotBlank} accepts text.
     */
    @Test
    void requireNotBlankAcceptsText() {
        assertThatNoException().isThrownBy(() -> Guards.requireNotBlank(TEXT, FIELD_VALUE));
    }

    /**
     * Verifies {@code requireNotBlank} rejects {@code null}, empty and whitespace-only values with {@code MSG_BLANK}.
     *
     * @param value the blank value
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n"})
    void requireNotBlankRejectsBlank(String value) {
        assertValidationFailure(() -> Guards.requireNotBlank(value, FIELD_VALUE),
                String.format(MSG_BLANK, FIELD_VALUE));
    }

    /**
     * Verifies {@code requireAtLeast} accepts the minimum and anything above it.
     *
     * @param value a value at or above {@code MIN}
     */
    @ParameterizedTest
    @ValueSource(longs = {MIN, MAX, Long.MAX_VALUE})
    void requireAtLeastAcceptsMinimumAndAbove(long value) {
        assertThatNoException().isThrownBy(() -> Guards.requireAtLeast(value, MIN, FIELD_VALUE));
    }

    /**
     * Verifies {@code requireAtLeast} rejects a value below the minimum and reports both numbers.
     */
    @Test
    void requireAtLeastRejectsBelowMinimum() {
        long belowMin = MIN - 1;
        assertValidationFailure(() -> Guards.requireAtLeast(belowMin, MIN, FIELD_VALUE),
                String.format(MSG_AT_LEAST, FIELD_VALUE, MIN, belowMin));
    }

    /**
     * Verifies {@code requireBetween} accepts both inclusive bounds.
     *
     * @param value {@code MIN} or {@code MAX}
     */
    @ParameterizedTest
    @ValueSource(longs = {MIN, MAX})
    void requireBetweenAcceptsInclusiveBounds(long value) {
        assertThatNoException().isThrownBy(() -> Guards.requireBetween(value, MIN, MAX, FIELD_VALUE));
    }

    /**
     * Verifies {@code requireBetween} rejects values just outside either bound with {@code MSG_BETWEEN}.
     *
     * @param value a value one below {@code MIN} or one above {@code MAX}
     */
    @ParameterizedTest
    @ValueSource(longs = {MIN - 1, MAX + 1})
    void requireBetweenRejectsOutOfRange(long value) {
        assertValidationFailure(() -> Guards.requireBetween(value, MIN, MAX, FIELD_VALUE),
                String.format(MSG_BETWEEN, FIELD_VALUE, MIN, MAX, value));
    }

    /**
     * Verifies {@code requireMaxLength} accepts a value exactly at the limit.
     */
    @Test
    void requireMaxLengthAcceptsLimit() {
        assertThatNoException().isThrownBy(() -> Guards.requireMaxLength(TEXT, MAX_LENGTH, FIELD_VALUE));
    }

    /**
     * Verifies {@code requireMaxLength} rejects a value over the limit and reports the actual length.
     */
    @Test
    void requireMaxLengthRejectsOverLimit() {
        assertValidationFailure(() -> Guards.requireMaxLength(TOO_LONG, MAX_LENGTH, FIELD_VALUE),
                String.format(MSG_MAX_LENGTH, FIELD_VALUE, MAX_LENGTH, TOO_LONG.length()));
    }

    /**
     * Verifies {@code requireMatches} accepts a value that matches the whole pattern.
     */
    @Test
    void requireMatchesAcceptsMatch() {
        assertThatNoException().isThrownBy(() -> Guards.requireMatches(KEBAB, KEBAB_CASE, FIELD_VALUE));
    }

    /**
     * Verifies {@code requireMatches} rejects a non-matching value with {@code MSG_INVALID_FORMAT}, without echoing it.
     */
    @Test
    void requireMatchesRejectsMismatch() {
        assertValidationFailure(() -> Guards.requireMatches(NOT_KEBAB, KEBAB_CASE, FIELD_VALUE),
                String.format(MSG_INVALID_FORMAT, FIELD_VALUE));
    }

    /**
     * Verifies {@code requireDistinct} accepts an empty collection and one whose keys are all different.
     */
    @Test
    void requireDistinctAcceptsDistinctKeys() {
        assertThatNoException().isThrownBy(() -> Guards.requireDistinct(List.<String>of(), String::length,
                REPEATED_FORMAT));
        assertThatNoException().isThrownBy(() -> Guards.requireDistinct(List.of(FIRST_REPEATED, SECOND_REPEATED),
                value -> value, REPEATED_FORMAT));
    }

    /**
     * Verifies {@code requireDistinct} rejects a repeated key and names it in the message.
     */
    @Test
    void requireDistinctRejectsRepeatedKey() {
        assertValidationFailure(() -> Guards.requireDistinct(List.of(FIRST_REPEATED, SECOND_REPEATED, FIRST_REPEATED),
                value -> value, REPEATED_FORMAT), String.format(REPEATED_FORMAT, FIRST_REPEATED));
    }

    /**
     * Verifies {@code requireDistinct} compares the extracted keys, not the values, and reports the first repeat.
     */
    @Test
    void requireDistinctComparesKeysAndReportsFirstRepeat() {
        List<String> values = List.of("ax", "by", "az", "bw");
        assertValidationFailure(() -> Guards.requireDistinct(values, value -> value.substring(0, 1), REPEATED_FORMAT),
                String.format(REPEATED_FORMAT, FIRST_REPEATED));
    }
}
