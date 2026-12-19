package com.crateo.platform.core.persistence;

import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_TEXT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests {@code LikePatterns.startsWith}: the text matches literally, so {@code %}, {@code _} and the escape character
 * are escaped, surrounding whitespace is dropped, and a null text is refused.
 */
class LikePatternsTest {

    /**
     * Verifies plain text gets only the trailing wildcard, and surrounding whitespace is dropped.
     *
     * @param text     the text as typed
     * @param expected the pattern
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"dan|dan%", "'  dan  '|dan%", "Dangote Foods|Dangote Foods%"})
    void appendsTheWildcardToPlainText(String text, String expected) {
        assertThat(LikePatterns.startsWith(text)).isEqualTo(expected);
    }

    /**
     * Verifies {@code %}, {@code _} and the escape character {@code !} are each escaped with {@code !}, so they match
     * themselves.
     *
     * @param text     the text as typed
     * @param expected the pattern
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"50%|50!%%", "a_b|a!_b%", "wow!|wow!!%", "%_!|!%!_!!%"})
    void escapesTheSpecialCharacters(String text, String expected) {
        assertThat(LikePatterns.startsWith(text)).isEqualTo(expected);
    }

    /**
     * Verifies a blank text gives a pattern that matches every value, as the caller decides whether to search at all.
     */
    @Test
    void blankTextMatchesEveryValue() {
        assertThat(LikePatterns.startsWith("  ")).isEqualTo("%");
    }

    /**
     * Verifies a {@code null} text is rejected with {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullText() {
        Throwable thrown = catchThrowable(() -> LikePatterns.startsWith(null));

        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(String.format(MSG_REQUIRED, FIELD_TEXT));
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
