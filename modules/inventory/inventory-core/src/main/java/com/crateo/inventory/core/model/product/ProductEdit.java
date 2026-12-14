package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_COST_PRICE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_DETAILS;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A change to a product's details and, optionally, its cost, on top of the version the user last read.
 *
 * @param productId the product
 * @param version   the version the caller last read
 * @param updatedBy the user making the change
 * @param details   the new SKU, name, category, barcode, VAT class and reorder point
 * @param costPrice the new cost of one base unit, in kobo, or {@code null} to keep the current one
 */
public record ProductEdit(
        @NotNull UUID productId,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull UUID updatedBy,
        @NotNull @Valid ProductDetails details,
        @Nullable @Min(MIN_AMOUNT) Long costPrice
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when any object component but {@code costPrice}
     *                         is null, or {@code version} or {@code costPrice} is negative
     */
    public ProductEdit {
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
        Guards.requireAtLeast(version, MIN_AGGREGATE_VERSION, FIELD_VERSION);
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
        Guards.requireNonNull(details, FIELD_DETAILS);
        if (Objects.nonNull(costPrice)) {
            Guards.requireAtLeast(costPrice, MIN_AMOUNT, FIELD_COST_PRICE);
        }
    }
}
