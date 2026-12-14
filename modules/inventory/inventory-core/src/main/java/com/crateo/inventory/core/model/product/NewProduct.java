package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.BASE_UNIT_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_BASE_UNIT_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PACK_QTY_REPEATED;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_UNIT_NAME_REPEATED;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_BASE_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_BASE_UNIT;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_COST_PRICE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_DETAILS;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PACK_UNITS;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_PACK_UNITS;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_PACK_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_PACK_UNITS;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;

/**
 * A product a user adds to their business, with its base unit and pack units.
 *
 * @param businessId the business, the tenant
 * @param createdBy  the user adding it
 * @param details    the SKU, name, category, barcode, VAT class and reorder point
 * @param costPrice  the cost of one base unit, in kobo, or {@code null} for 0
 * @param baseUnit   the unit stock is counted in, holding 1
 * @param packUnits  units holding a whole number of base units, each a different number and none of them 1
 */
public record NewProduct(
        @NotNull UUID businessId,
        @NotNull UUID createdBy,
        @NotNull @Valid ProductDetails details,
        @Nullable @Min(MIN_AMOUNT) Long costPrice,
        @NotNull @Valid NewUnit baseUnit,
        @NotNull @Size(max = MAX_PACK_UNITS) List<@NotNull @Valid NewUnit> packUnits
) {

    /**
     * Validates the record and makes {@code packUnits} an immutable copy. O(n) in the number of units.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when any object component is null,
     *                         {@code costPrice} is negative, {@code baseUnit} does not hold exactly 1, there are more
     *                         than {@code MAX_PACK_UNITS} pack units, a pack unit holds fewer than
     *                         {@code MIN_PACK_QTY}, or two units share a name (ignoring case and accents) or two
     *                         pack units a quantity
     */
    public NewProduct {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(createdBy, FIELD_CREATED_BY);
        Guards.requireNonNull(details, FIELD_DETAILS);
        if (Objects.nonNull(costPrice)) {
            Guards.requireAtLeast(costPrice, MIN_AMOUNT, FIELD_COST_PRICE);
        }
        Guards.requireNonNull(baseUnit, FIELD_BASE_UNIT);
        Guards.requireNonNull(packUnits, FIELD_PACK_UNITS);
        Guards.requireBetween(packUnits.size(), MIN_PACK_UNITS, MAX_PACK_UNITS, FIELD_PACK_UNITS);
        packUnits = List.copyOf(packUnits);
        if (baseUnit.baseQty() != BASE_UNIT_QTY) {
            throw invalid(String.format(DETAIL_BASE_UNIT_QTY, baseUnit.baseQty()));
        }
        requireDistinctUnits(baseUnit, packUnits);
    }

    /**
     * Checks every pack unit holds at least {@code MIN_PACK_QTY} and a quantity no other pack unit holds, and no two
     * units share a name, compared by {@code nameKey}. O(n) with two hash sets.
     *
     * @param baseUnit  the base unit
     * @param packUnits the pack units
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} naming the first repeated name or quantity
     */
    private static void requireDistinctUnits(NewUnit baseUnit, List<NewUnit> packUnits) {
        Set<String> names = new HashSet<>();
        Set<Long> quantities = new HashSet<>();
        names.add(nameKey(baseUnit.name()));
        for (NewUnit packUnit : packUnits) {
            Guards.requireAtLeast(packUnit.baseQty(), MIN_PACK_QTY, FIELD_BASE_QTY);
            if (!names.add(nameKey(packUnit.name()))) {
                throw invalid(String.format(DETAIL_UNIT_NAME_REPEATED, packUnit.name()));
            }
            if (!quantities.add(packUnit.baseQty())) {
                throw invalid(String.format(DETAIL_PACK_QTY_REPEATED, packUnit.baseQty()));
            }
        }
    }

    /**
     * Returns {@code name} as two unit names are compared, close to the column's {@code _ai_ci} collation: trimmed,
     * with single spaces, without accents, in lower case.
     *
     * @param name the unit's name
     * @return its comparison key
     */
    private static String nameKey(String name) {
        return StringUtils.stripAccents(StringUtils.normalizeSpace(name)).toLowerCase(Locale.ROOT);
    }

    /**
     * Builds the {@code COMMON_VALIDATION_FAILED} error with {@code detail}.
     *
     * @param detail the message
     * @return the error
     */
    private static CrateoException invalid(String detail) {
        return new CrateoException(CommonErrorCode.VALIDATION_FAILED, detail);
    }
}
