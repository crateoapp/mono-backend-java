package com.crateo.inventory.api.dto.result;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_SKU;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_UNITS;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_VAT_CLASS;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.tax.VatClass;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

/**
 * A product and its units, as {@code InventoryQueryApi.findProducts} returns it.
 *
 * @param productId the product
 * @param sku       its SKU
 * @param name      its name
 * @param vatClass  how VAT applies to it
 * @param active    whether new documents may use it
 * @param units     its units, base and pack, active or not; kept as an unmodifiable copy
 */
public record ProductSummary(
        @NotNull UUID productId,
        @NotBlank String sku,
        @NotBlank String name,
        @NotNull VatClass vatClass,
        boolean active,
        @NotNull List<@NotNull @Valid UnitSummary> units
) {

    /**
     * Validates the record, then keeps an unmodifiable copy of {@code units}.
     *
     * @throws CrateoException      with {@code COMMON_VALIDATION_FAILED} when {@code productId}, {@code vatClass} or
     *                              {@code units} is null, or {@code sku} or {@code name} is blank
     * @throws NullPointerException when {@code units} holds a null unit
     */
    public ProductSummary {
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
        Guards.requireNotBlank(sku, FIELD_SKU);
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireNonNull(vatClass, FIELD_VAT_CLASS);
        Guards.requireNonNull(units, FIELD_UNITS);
        units = List.copyOf(units);
    }
}
