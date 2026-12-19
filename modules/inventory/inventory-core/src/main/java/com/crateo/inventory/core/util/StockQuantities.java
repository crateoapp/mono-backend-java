package com.crateo.inventory.core.util;

import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_QTY_TOO_LARGE;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_UNIT_NOT_ACTIVE;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_BASE_QTY;

import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.entity.ProductUnit;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import java.util.UUID;

/**
 * Looks up a product's active unit and converts quantities in it to base units, for every service that posts stock.
 */
public final class StockQuantities {

    /**
     * Not instantiable.
     */
    private StockQuantities() {
    }

    /**
     * Returns {@code product}'s unit {@code unitId}, if it is active.
     *
     * @param product the product
     * @param unitId  the unit
     * @return the unit
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when the product has no such active unit
     */
    public static ProductUnit requireUnit(Product product, UUID unitId) {
        return product.findUnit(unitId).filter(ProductUnit::isActive).orElseThrow(() -> new CrateoException(
                CommonErrorCode.NOT_FOUND, String.format(DETAIL_UNIT_NOT_ACTIVE, product.getId(), unitId)));
    }

    /**
     * Converts {@code qty} of {@code unit} to base units.
     *
     * @param product the product, for the message
     * @param unit    the unit
     * @param qty     the signed quantity; never zero
     * @return the signed quantity in base units
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when the result is beyond {@code MAX_BASE_QTY}
     */
    public static long baseQtyOf(Product product, ProductUnit unit, long qty) {
        if (unit.getBaseQty() > MAX_BASE_QTY / Math.abs(qty)) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED, String.format(DETAIL_QTY_TOO_LARGE,
                    product.getId()));
        }
        return qty * unit.getBaseQty();
    }
}
