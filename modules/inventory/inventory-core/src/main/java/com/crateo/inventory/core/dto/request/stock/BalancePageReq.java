package com.crateo.inventory.core.dto.request.stock;

import com.crateo.platform.core.web.CursorPageReq;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Query parameters of {@code GET /stock/balances}: the page, the location and an optional product.
 */
public class BalancePageReq extends CursorPageReq {

    @NotNull
    private @Nullable UUID locationId;

    private @Nullable UUID productId;

    /**
     * Returns the location whose stock to list.
     *
     * @return the {@code locationId}; required
     */
    public @Nullable UUID getLocationId() {
        return locationId;
    }

    /**
     * Sets the location whose stock to list.
     *
     * @param locationId the location
     */
    public void setLocationId(@Nullable UUID locationId) {
        this.locationId = locationId;
    }

    /**
     * Returns the only product to list.
     *
     * @return the {@code productId}, or {@code null} for every product
     */
    public @Nullable UUID getProductId() {
        return productId;
    }

    /**
     * Sets the only product to list.
     *
     * @param productId the product, or {@code null} for every product
     */
    public void setProductId(@Nullable UUID productId) {
        this.productId = productId;
    }
}
