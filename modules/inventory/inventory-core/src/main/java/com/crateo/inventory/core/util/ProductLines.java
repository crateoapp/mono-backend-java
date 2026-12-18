package com.crateo.inventory.core.util;

import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_PRODUCT_REPEATED;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Checks on the product IDs of a request's lines.
 */
public final class ProductLines {

    /**
     * Not instantiable.
     */
    private ProductLines() {
    }

    /**
     * Checks that no product is on two lines. O(n) with a set.
     *
     * @param productIds the product of each line
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a product is repeated
     */
    public static void requireDistinct(List<UUID> productIds) {
        Set<UUID> seen = new HashSet<>();
        for (UUID productId : productIds) {
            if (!seen.add(productId)) {
                throw new CrateoException(CommonErrorCode.VALIDATION_FAILED, String.format(DETAIL_PRODUCT_REPEATED,
                        productId));
            }
        }
    }
}
