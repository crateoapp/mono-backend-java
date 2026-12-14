package com.crateo.customer.core.dto.response;

import com.crateo.customer.core.model.BusinessAddress;
import com.crateo.customer.core.model.StoredBusinessSettings;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * The body of {@code GET /business}, {@code PUT /business} and the {@code /business/logo} routes.
 *
 * @param businessId    the business
 * @param version       the version the next save must name
 * @param name          the trading name
 * @param legalName     the registered legal name, or {@code null} until first saved
 * @param tin           the tax identification number, or {@code null}
 * @param vatRegistered whether the business charges VAT
 * @param invoicePrefix the prefix of invoices issued from now on
 * @param address       the business address, or {@code null} until first saved
 * @param logoUrl       the permanent public link to the logo, or {@code null} until one is uploaded
 */
public record BusinessSettingsRes(
        @NonNull UUID businessId,
        long version,
        @NonNull String name,
        @Nullable String legalName,
        @Nullable String tin,
        boolean vatRegistered,
        @NonNull String invoicePrefix,
        @Nullable AddressRes address,
        @Nullable String logoUrl
) {

    /**
     * Returns the response for {@code stored}, with its logo at {@code logoUrl}.
     *
     * @param stored  the stored settings
     * @param logoUrl the link to the logo, or {@code null} when there is none
     * @return the response
     */
    public static @NonNull BusinessSettingsRes from(@NonNull StoredBusinessSettings stored, @Nullable String logoUrl) {
        BusinessAddress address = stored.address();
        AddressRes addressRes = Objects.isNull(address) ? null : AddressRes.from(address);
        return new BusinessSettingsRes(stored.businessId(), stored.version(), stored.name(), stored.legalName(),
                stored.tin(), stored.vatRegistered(), stored.invoicePrefix(), addressRes, logoUrl);
    }
}
