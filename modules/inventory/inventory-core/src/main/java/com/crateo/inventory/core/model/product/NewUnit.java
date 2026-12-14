package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.BASE_UNIT_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_BASE_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_SELL_PRICE;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_UNIT_NAME_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;

/**
 * A unit a new product is counted or sold in.
 *
 * @param name      the unit's name, e.g. piece or carton
 * @param baseQty   base units in one of it; 1 for the base unit
 * @param sellPrice the selling price of one, in kobo, or {@code null} when not sold in it
 */
public record NewUnit(
        @NotBlank @Size(max = MAX_UNIT_NAME_LENGTH) String name,
        @Min(BASE_UNIT_QTY) long baseQty,
        @Nullable @Min(MIN_AMOUNT) Long sellPrice
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code name} is blank or too long,
     *                         {@code baseQty} is below 1, or {@code sellPrice} is negative
     */
    public NewUnit {
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireMaxLength(name, MAX_UNIT_NAME_LENGTH, FIELD_NAME);
        Guards.requireAtLeast(baseQty, BASE_UNIT_QTY, FIELD_BASE_QTY);
        if (Objects.nonNull(sellPrice)) {
            Guards.requireAtLeast(sellPrice, MIN_AMOUNT, FIELD_SELL_PRICE);
        }
    }

    /**
     * Returns this unit with its name trimmed and each run of whitespace in it made one space.
     *
     * @return the normalized unit
     */
    public NewUnit normalized() {
        return new NewUnit(StringUtils.normalizeSpace(name), baseQty, sellPrice);
    }
}
