package com.crateo.customer.core.model;

import static com.crateo.customer.api.CustomerApiConstants.FIELD_ADDRESS;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_TIN;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_TIN_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.FIELD_NOTES;
import static com.crateo.customer.core.constant.SupplierConstants.FIELD_PHONE;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_ADDRESS_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_NOTES_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_PHONE_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_SUPPLIER_NAME_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.PHONE_PATTERN;
import static com.crateo.customer.core.constant.SupplierConstants.PHONE_REGEX;
import static com.crateo.platform.contracts.Constants.EMAIL_PATTERN;
import static com.crateo.platform.contracts.Constants.EMAIL_REGEX;
import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;

/**
 * What a business knows about a supplier. Only the name is required. The record keeps the values trimmed: the name
 * with each run of whitespace made one space, and an optional value that is blank as {@code null}.
 *
 * @param name    the supplier's name, unique in the business ignoring case and accents
 * @param phone   a phone number, or {@code null}
 * @param email   an email address, or {@code null}
 * @param address the address on one line, or {@code null}
 * @param tin     the tax identification number as given, or {@code null}
 * @param notes   free notes, or {@code null}
 */
public record SupplierDetails(
        @NotBlank @Size(max = MAX_SUPPLIER_NAME_LENGTH) String name,
        @Nullable @Pattern(regexp = PHONE_REGEX) String phone,
        @Nullable @Pattern(regexp = EMAIL_REGEX) @Size(max = MAX_EMAIL_LENGTH) String email,
        @Nullable @Size(max = MAX_ADDRESS_LENGTH) String address,
        @Nullable @Size(max = MAX_TIN_LENGTH) String tin,
        @Nullable @Size(max = MAX_NOTES_LENGTH) String notes
) {

    /**
     * Validates the record and normalizes its text.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code name} is blank, a value is longer than
     *                         its column, or {@code phone} or {@code email} is not shaped like one
     */
    public SupplierDetails {
        Guards.requireNotBlank(name, FIELD_NAME);
        name = StringUtils.normalizeSpace(name);
        Guards.requireMaxLength(name, MAX_SUPPLIER_NAME_LENGTH, FIELD_NAME);
        phone = optionalText(phone, FIELD_PHONE, MAX_PHONE_LENGTH);
        if (Objects.nonNull(phone)) {
            Guards.requireMatches(phone, PHONE_PATTERN, FIELD_PHONE);
        }
        email = optionalText(email, FIELD_EMAIL, MAX_EMAIL_LENGTH);
        if (Objects.nonNull(email)) {
            Guards.requireMatches(email, EMAIL_PATTERN, FIELD_EMAIL);
        }
        address = optionalText(address, FIELD_ADDRESS, MAX_ADDRESS_LENGTH);
        tin = optionalText(tin, FIELD_TIN, MAX_TIN_LENGTH);
        notes = optionalText(notes, FIELD_NOTES, MAX_NOTES_LENGTH);
    }

    /**
     * Returns {@code value} trimmed, or {@code null} when it is blank, after checking its length.
     *
     * @param value     the value as sent
     * @param field     its field name, for messages
     * @param maxLength the longest the trimmed value may be
     * @return the trimmed value, or {@code null}
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when the trimmed value is too long
     */
    private static @Nullable String optionalText(@Nullable String value, String field, int maxLength) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        String trimmed = value.trim();
        Guards.requireMaxLength(trimmed, maxLength, field);
        return trimmed;
    }
}
