package com.crateo.auth.core.util;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.user.UserConstants.FULLY_MASKED_EMAIL;
import static com.crateo.auth.core.constant.user.UserConstants.MASKED_EMAIL_FORMAT;
import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_INVALID_FORMAT;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code Emails}: normalizing for storage and lookup, and masking for logs.
 */
class EmailsTest {

    private static final String PADDED_MIXED_CASE = "  Ada@Example.COM ";
    private static final String NOT_AN_EMAIL = "ada.example.com";
    private static final String BLANK = " ";
    private static final String DOMAIN = "@example.com";
    private static final String FIRST_LETTER = "a";
    private static final String EMOJI_LOCAL_EMAIL = "😀ada@example.com";
    private static final String EMOJI = "😀";
    private static final char FILLER = 'a';

    /**
     * Verifies {@code normalize} trims and lower-cases a valid email.
     */
    @Test
    void normalizeTrimsAndLowerCases() {
        assertThat(Emails.normalize(PADDED_MIXED_CASE)).isEqualTo(EMAIL);
    }

    /**
     * Verifies {@code normalize} rejects a blank email with {@code MSG_BLANK}.
     */
    @Test
    void normalizeRejectsBlank() {
        assertValidationFailure(() -> Emails.normalize(BLANK), String.format(MSG_BLANK, FIELD_EMAIL));
    }

    /**
     * Verifies {@code normalize} rejects an email longer than {@code MAX_EMAIL_LENGTH} with {@code MSG_MAX_LENGTH}.
     */
    @Test
    void normalizeRejectsTooLong() {
        String tooLong = tooLongEmail();

        assertValidationFailure(() -> Emails.normalize(tooLong),
                String.format(MSG_MAX_LENGTH, FIELD_EMAIL, MAX_EMAIL_LENGTH, tooLong.length()));
    }

    /**
     * Verifies {@code normalize} rejects a value that is not an email with {@code MSG_INVALID_FORMAT}.
     */
    @Test
    void normalizeRejectsBadFormat() {
        assertValidationFailure(() -> Emails.normalize(NOT_AN_EMAIL), String.format(MSG_INVALID_FORMAT, FIELD_EMAIL));
    }

    /**
     * Verifies {@code mask} keeps the first character and the domain, lower-cased.
     */
    @Test
    void maskKeepsFirstCharacterAndDomain() {
        assertThat(Emails.mask(PADDED_MIXED_CASE)).isEqualTo(String.format(MASKED_EMAIL_FORMAT, FIRST_LETTER, DOMAIN));
    }

    /**
     * Verifies {@code mask} keeps a whole first character even when it takes two {@code char}s.
     */
    @Test
    void maskKeepsWholeFirstCodePoint() {
        assertThat(Emails.mask(EMOJI_LOCAL_EMAIL)).isEqualTo(String.format(MASKED_EMAIL_FORMAT, EMOJI, DOMAIN));
    }

    /**
     * Verifies {@code mask} hides everything for a missing, blank, too long or malformed value.
     */
    @Test
    void maskHidesEverythingWhenNotAnEmail() {
        assertThat(Emails.mask(null)).isEqualTo(FULLY_MASKED_EMAIL);
        assertThat(Emails.mask(BLANK)).isEqualTo(FULLY_MASKED_EMAIL);
        assertThat(Emails.mask(tooLongEmail())).isEqualTo(FULLY_MASKED_EMAIL);
        assertThat(Emails.mask(NOT_AN_EMAIL)).isEqualTo(FULLY_MASKED_EMAIL);
    }

    /**
     * Returns a well-formed email one character longer than {@code MAX_EMAIL_LENGTH}.
     *
     * @return the email
     */
    private static String tooLongEmail() {
        return StringUtils.repeat(FILLER, MAX_EMAIL_LENGTH + 1 - DOMAIN.length()) + DOMAIN;
    }
}
