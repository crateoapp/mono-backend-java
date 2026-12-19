package com.crateo.customer.api.dto.query;

import static com.crateo.customer.api.CustomerApiConstants.FIELD_SUPPLIER_IDS;
import static com.crateo.customer.api.CustomerApiConstants.MAX_SUPPLIER_IDS;
import static com.crateo.customer.api.CustomerApiConstants.MIN_SUPPLIER_IDS;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

/**
 * Asks for the suppliers {@code supplierIds} of {@code businessId}, e.g. before a purchase order names one. Capped at
 * {@code MAX_SUPPLIER_IDS} instead of paged, since it looks IDs up rather than listing.
 *
 * @param businessId  the business the suppliers must belong to
 * @param supplierIds the IDs to look up, at least one; kept as an unmodifiable copy
 */
public record SuppliersQuery(
        @NotNull UUID businessId,
        @NotEmpty @Size(max = MAX_SUPPLIER_IDS) Set<@NotNull UUID> supplierIds
) {

    /**
     * Validates the record, then keeps an unmodifiable copy of {@code supplierIds}.
     *
     * @throws CrateoException      with {@code COMMON_VALIDATION_FAILED} when a component is null, or
     *                              {@code supplierIds} is empty or holds more than {@code MAX_SUPPLIER_IDS}
     * @throws NullPointerException when {@code supplierIds} holds a null ID
     */
    public SuppliersQuery {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(supplierIds, FIELD_SUPPLIER_IDS);
        Guards.requireBetween(supplierIds.size(), MIN_SUPPLIER_IDS, MAX_SUPPLIER_IDS, FIELD_SUPPLIER_IDS);
        supplierIds = Set.copyOf(supplierIds);
    }
}
