package com.crateo.customer.core.model;

import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;

import com.crateo.customer.core.entity.Business;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A business's settings as stored, with the version a save must name. Until the owner first saves them, the legal
 * name and address are {@code null} and the rest hold their sign-up defaults.
 *
 * @param businessId    the business
 * @param version       the version a save must name
 * @param name          the trading name
 * @param legalName     the registered legal name, if saved
 * @param tin           the tax identification number, if any
 * @param vatRegistered whether the business charges VAT
 * @param invoicePrefix the prefix of invoices issued from now on
 * @param address       the business address, if saved
 */
public record StoredBusinessSettings(
        @NotNull UUID businessId,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotBlank String name,
        @Nullable String legalName,
        @Nullable String tin,
        boolean vatRegistered,
        @NotBlank String invoicePrefix,
        @Nullable @Valid BusinessAddress address
) {

    /**
     * Reads the settings of {@code business}; the address is {@code null} until its first line is saved.
     *
     * @param business the stored business
     * @return its settings
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a saved address is incomplete
     */
    public static @NonNull StoredBusinessSettings from(@NotNull Business business) {
        String line1 = business.getAddressLine1();
        BusinessAddress address = Objects.isNull(line1) ? null : new BusinessAddress(line1,
                business.getAddressLine2(), business.getCity(), business.getRegion(), business.getPostalCode(),
                business.getCountryCode());
        return new StoredBusinessSettings(business.getId(), business.getVersion(), business.getName(),
                business.getLegalName(), business.getTin(), business.isVatRegistered(), business.getInvoicePrefix(),
                address);
    }

    /**
     * Builds the stored settings of {@code businessId} at {@code version} from {@code settings} just saved.
     *
     * @param businessId the business
     * @param settings   the saved settings
     * @param version    the version after the save
     * @return the stored settings
     */
    public static @NonNull StoredBusinessSettings of(
            @NotNull UUID businessId,
            @NotNull BusinessSettings settings,
            @Min(MIN_AGGREGATE_VERSION) long version
    ) {
        return new StoredBusinessSettings(businessId, version, settings.name(), settings.legalName(), settings.tin(),
                settings.vatRegistered(), settings.invoicePrefix(), settings.address());
    }
}
