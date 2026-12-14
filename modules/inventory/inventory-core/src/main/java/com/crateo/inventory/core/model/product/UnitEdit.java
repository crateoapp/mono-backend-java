package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_SELL_PRICE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_UNIT_NAME_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Objects;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;

/**
 * A new name and selling price for one unit of a product, on top of the version the user last read.
 *
 * @param productId the product
 * @param unitId    the unit
 * @param version   the version the caller last read
 * @param updatedBy the user making the change
 * @param name      the unit's name
 * @param sellPrice the selling price of one, in kobo, or {@code null} to clear it
 */
public record UnitEdit(
        @NotNull UUID productId,
        @NotNull UUID unitId,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull UUID updatedBy,
        @NotBlank @Size(max = MAX_UNIT_NAME_LENGTH) String name,
        @Nullable @Min(MIN_AMOUNT) Long sellPrice
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when an ID or {@code updatedBy} is null,
     *                         {@code version} or {@code sellPrice} is negative, or {@code name} is blank or too long
     */
    public UnitEdit {
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
        Guards.requireNonNull(unitId, FIELD_UNIT_ID);
        Guards.requireAtLeast(version, MIN_AGGREGATE_VERSION, FIELD_VERSION);
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireMaxLength(name, MAX_UNIT_NAME_LENGTH, FIELD_NAME);
        if (Objects.nonNull(sellPrice)) {
            Guards.requireAtLeast(sellPrice, MIN_AMOUNT, FIELD_SELL_PRICE);
        }
    }

    /**
     * Returns the name trimmed, with each run of whitespace in it made one space, as stored.
     *
     * @return the normalized name
     */
    public String normalizedName() {
        return StringUtils.normalizeSpace(name);
    }
}
