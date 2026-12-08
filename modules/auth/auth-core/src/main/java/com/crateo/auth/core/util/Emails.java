package com.crateo.auth.core.util;

import static com.crateo.auth.core.constant.UserConstants.EMAIL_PATTERN;
import static com.crateo.auth.core.constant.UserConstants.FIELD_EMAIL;
import static com.crateo.auth.core.constant.UserConstants.MAX_EMAIL_LENGTH;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.NotBlank;
import java.util.Locale;

/**
 * Checks and normalises email addresses, so one address always finds the same user however it is typed.
 */
public final class Emails {

    /**
     * Not instantiable.
     */
    private Emails() {
    }

    /**
     * Returns {@code email} trimmed and lower-cased, after checking it is not blank, at most {@code MAX_EMAIL_LENGTH}
     * characters and shaped like {@code EMAIL_REGEX}. Domains are case-insensitive, and no mainstream provider treats
     * the local part as case-sensitive, so lower-casing the whole address is safe.
     *
     * @param email the address as typed
     * @return the normalised address
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code email} is blank, too long or not shaped
     *                                                             like an email address
     */
    public static String normalize(@NotBlank String email) {
        Guards.requireNotBlank(email, FIELD_EMAIL);
        String trimmed = email.trim();
        Guards.requireMaxLength(trimmed, MAX_EMAIL_LENGTH, FIELD_EMAIL);
        Guards.requireMatches(trimmed, EMAIL_PATTERN, FIELD_EMAIL);
        return trimmed.toLowerCase(Locale.ROOT);
    }
}
