package com.crateo.customer.core.model;

import static com.crateo.customer.api.CustomerApiConstants.FIELD_ADDRESS;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_INVOICE_PREFIX;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_LEGAL_NAME;
import static com.crateo.customer.core.constant.BusinessConstants.MSG_TIN_REQUIRED_WHEN_VAT_REGISTERED;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;

import com.crateo.customer.api.event.BusinessProfileChanged;
import com.crateo.customer.core.dto.request.BusinessSettingsReq;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A business's editable settings as they will be stored: trimmed, with a VAT-registered business always holding a
 * TIN.
 *
 * @param name          the trading name
 * @param legalName     the registered legal name
 * @param tin           the tax identification number, if any
 * @param vatRegistered whether the business charges VAT
 * @param invoicePrefix the prefix of invoices issued from now on
 * @param address       the business address
 */
public record BusinessSettings(
        @NotBlank String name,
        @NotBlank String legalName,
        @Nullable String tin,
        boolean vatRegistered,
        @NotBlank String invoicePrefix,
        @NotNull @Valid BusinessAddress address
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code name}, {@code legalName} or
     *                         {@code invoicePrefix} is blank, {@code address} is null, or {@code vatRegistered} is
     *                         true without a {@code tin}
     */
    public BusinessSettings {
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireNotBlank(legalName, FIELD_LEGAL_NAME);
        Guards.requireNotBlank(invoicePrefix, FIELD_INVOICE_PREFIX);
        Guards.requireNonNull(address, FIELD_ADDRESS);
        if (vatRegistered && Objects.isNull(tin)) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED, MSG_TIN_REQUIRED_WHEN_VAT_REGISTERED);
        }
    }

    /**
     * Builds the settings to store from {@code request}: names trimmed, a blank TIN {@code null}.
     *
     * @param request the settings as sent
     * @return the settings to store
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code vatRegistered} is true without a TIN,
     *                         or the country code names no country
     */
    public static @NonNull BusinessSettings from(@NotNull BusinessSettingsReq request) {
        return new BusinessSettings(request.name().trim(), request.legalName().trim(),
                StringUtils.trimToNull(request.tin()), request.vatRegistered(), request.invoicePrefix(),
                BusinessAddress.from(request.address()));
    }

    /**
     * Builds the {@code BusinessProfileChanged} event announcing these settings for {@code businessId}.
     *
     * @param businessId the business
     * @return the event
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code businessId} is null
     */
    public @NonNull BusinessProfileChanged changedEvent(@NotNull UUID businessId) {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        return new BusinessProfileChanged(businessId, name, legalName, tin, vatRegistered, invoicePrefix,
                address.toEvent());
    }
}
