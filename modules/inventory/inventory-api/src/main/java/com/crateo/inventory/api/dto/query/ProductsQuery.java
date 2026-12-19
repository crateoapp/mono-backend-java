package com.crateo.inventory.api.dto.query;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_IDS;
import static com.crateo.inventory.api.InventoryApiConstants.MAX_PRODUCT_IDS;
import static com.crateo.inventory.api.InventoryApiConstants.MIN_PRODUCT_IDS;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

/**
 * Asks for the products {@code productIds} of {@code businessId} with their units, e.g. before a purchase order names
 * them. Capped at {@code MAX_PRODUCT_IDS} instead of paged, since it looks IDs up rather than listing.
 *
 * @param businessId the business the products must belong to
 * @param productIds the IDs to look up, at least one; kept as an unmodifiable copy
 */
public record ProductsQuery(
        @NotNull UUID businessId,
        @NotEmpty @Size(max = MAX_PRODUCT_IDS) Set<@NotNull UUID> productIds
) {

    /**
     * Validates the record, then keeps an unmodifiable copy of {@code productIds}.
     *
     * @throws CrateoException      with {@code COMMON_VALIDATION_FAILED} when a component is null, or
     *                              {@code productIds} is empty or holds more than {@code MAX_PRODUCT_IDS}
     * @throws NullPointerException when {@code productIds} holds a null ID
     */
    public ProductsQuery {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(productIds, FIELD_PRODUCT_IDS);
        Guards.requireBetween(productIds.size(), MIN_PRODUCT_IDS, MAX_PRODUCT_IDS, FIELD_PRODUCT_IDS);
        productIds = Set.copyOf(productIds);
    }
}
