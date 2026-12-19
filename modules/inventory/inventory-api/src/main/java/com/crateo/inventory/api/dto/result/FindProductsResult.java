package com.crateo.inventory.api.dto.result;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCTS;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * The result of {@code InventoryQueryApi.findProducts}: the asked-for IDs that are products of the business, active or
 * not. An ID left out is unknown or another business's; the result never says which.
 *
 * @param products the matching products, possibly none; kept as an unmodifiable copy
 */
public record FindProductsResult(@NotNull List<@NotNull @Valid ProductSummary> products) {

    /**
     * Validates the record, then keeps an unmodifiable copy of {@code products}.
     *
     * @throws CrateoException      with {@code COMMON_VALIDATION_FAILED} when {@code products} is null
     * @throws NullPointerException when {@code products} holds a null product
     */
    public FindProductsResult {
        Guards.requireNonNull(products, FIELD_PRODUCTS);
        products = List.copyOf(products);
    }
}
