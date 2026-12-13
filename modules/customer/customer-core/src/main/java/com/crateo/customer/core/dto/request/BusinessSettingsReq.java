package com.crateo.customer.core.dto.request;

import static com.crateo.customer.api.CustomerApiConstants.BUSINESS_NAME_REGEX;
import static com.crateo.customer.core.constant.BusinessConstants.INVOICE_PREFIX_REGEX;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_LEGAL_NAME_LENGTH;
import static com.crateo.customer.core.constant.BusinessConstants.TIN_REGEX;
import static com.crateo.platform.contracts.Constants.MAX_BUSINESS_NAME_LENGTH;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code PUT /business}: every editable setting, replacing what is stored. The currency is not editable. A TIN
 * is required when {@code vatRegistered} is true, and the country code must name a real country;
 * {@code BusinessSettings} checks both.
 *
 * @param version       the settings version the caller last read; a save on top of a newer one is refused
 * @param name          the trading name, at least two words ({@code BUSINESS_NAME_REGEX}); stored trimmed
 * @param legalName     the registered legal name; stored trimmed
 * @param tin           the tax identification number in any country's format ({@code TIN_REGEX}), if any
 * @param vatRegistered whether the business charges VAT
 * @param invoicePrefix the prefix of invoices issued from now on ({@code INVOICE_PREFIX_REGEX})
 * @param address       the business address
 */
public record BusinessSettingsReq(
        @NotNull @PositiveOrZero Long version,
        @NotBlank @Size(max = MAX_BUSINESS_NAME_LENGTH) @Pattern(regexp = BUSINESS_NAME_REGEX) String name,
        @NotBlank @Size(max = MAX_LEGAL_NAME_LENGTH) String legalName,
        @Nullable @Pattern(regexp = TIN_REGEX) String tin,
        @NotNull Boolean vatRegistered,
        @NotBlank @Pattern(regexp = INVOICE_PREFIX_REGEX) String invoicePrefix,
        @NotNull @Valid AddressReq address
) {
}
