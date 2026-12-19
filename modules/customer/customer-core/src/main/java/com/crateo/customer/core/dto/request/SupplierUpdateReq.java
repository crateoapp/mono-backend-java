package com.crateo.customer.core.dto.request;

import static com.crateo.customer.core.constant.BusinessConstants.MAX_TIN_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_ADDRESS_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_NOTES_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_SUPPLIER_NAME_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.PHONE_REGEX;
import static com.crateo.platform.contracts.Constants.EMAIL_REGEX;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;

import com.crateo.customer.core.model.SupplierDetails;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code PUT /suppliers/{supplierId}}. The values replace the stored ones whole, so a value left out is
 * removed.
 *
 * @param version the version the caller last read; a change on top of a newer one is refused
 * @param name    the supplier's name, unique in the business ignoring case and accents
 * @param phone   a phone number, e.g. {@code 0803 123 4567}
 * @param email   an email address
 * @param address the address on one line
 * @param tin     the tax identification number, stored as given
 * @param notes   free notes
 */
public record SupplierUpdateReq(
        @NotNull @PositiveOrZero Long version,
        @NotBlank @Size(max = MAX_SUPPLIER_NAME_LENGTH) String name,
        @Nullable @Pattern(regexp = PHONE_REGEX) String phone,
        @Nullable @Pattern(regexp = EMAIL_REGEX) @Size(max = MAX_EMAIL_LENGTH) String email,
        @Nullable @Size(max = MAX_ADDRESS_LENGTH) String address,
        @Nullable @Size(max = MAX_TIN_LENGTH) String tin,
        @Nullable @Size(max = MAX_NOTES_LENGTH) String notes
) {

    /**
     * Returns the new values as the details a supplier is stored with.
     *
     * @return the details
     */
    public @NonNull SupplierDetails toDetails() {
        return new SupplierDetails(name, phone, email, address, tin, notes);
    }
}
