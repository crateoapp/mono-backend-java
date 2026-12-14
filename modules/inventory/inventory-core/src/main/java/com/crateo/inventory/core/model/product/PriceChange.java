package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PRODUCT_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * What changed in one price change: a product's cost, or one of its units' selling price. Amounts are in kobo.
 *
 * @param productId the product
 * @param unitId    the unit whose selling price changed, or {@code null} for the product's cost
 * @param oldPrice  the price before, or {@code null} when none was set
 * @param newPrice  the price after, or {@code null} when it was cleared
 */
public record PriceChange(
        @NotNull UUID productId,
        @Nullable UUID unitId,
        @Nullable BigDecimal oldPrice,
        @Nullable BigDecimal newPrice
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code productId} is null
     */
    public PriceChange {
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
    }
}
