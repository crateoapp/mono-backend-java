package com.crateo.auth.core.util;

import static com.crateo.auth.core.constant.user.UserConstants.EMAIL_AT;
import static com.crateo.auth.core.constant.user.UserConstants.FULLY_MASKED_EMAIL;
import static com.crateo.auth.core.constant.user.UserConstants.MASKED_EMAIL_FORMAT;
import static com.crateo.platform.contracts.Constants.EMAIL_PATTERN;
import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.NotBlank;
import java.util.Locale;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;

/**
 * Checks and normalises email addresses, so one address always finds the same user however it is typed, and masks
 * them for logs.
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

    /**
     * Returns {@code email} masked for logs, e.g. {@code s***@gmail.com}: the first character of the local part and
     * the domain, lower-cased like a stored address. Runs on unvalidated input (Spring logs a request body before
     * validating it), so anything blank, longer than {@code MAX_EMAIL_LENGTH} or not shaped like {@code EMAIL_REGEX}
     * becomes {@code FULLY_MASKED_EMAIL} instead; the shape allows no whitespace, so the result can never break a log
     * line. Never throws.
     *
     * @param email the address as typed, if any
     * @return the masked address
     */
    public static String mask(@Nullable String email) {
        if (StringUtils.isBlank(email)) {
            return FULLY_MASKED_EMAIL;
        }
        String trimmed = email.trim();
        if (trimmed.length() > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matcher(trimmed).matches()) {
            return FULLY_MASKED_EMAIL;
        }
        String lowered = trimmed.toLowerCase(Locale.ROOT);
        String firstCharacter = lowered.substring(0, lowered.offsetByCodePoints(0, 1));
        return String.format(MASKED_EMAIL_FORMAT, firstCharacter, lowered.substring(lowered.indexOf(EMAIL_AT)));
    }
}
