package com.crateo.inventory.core.dto.request.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_BARCODE_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_SKU_LENGTH;

import com.crateo.platform.core.web.CursorPageReq;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Query parameters of {@code GET /products}: the page, and optional filters. A missing filter matches every product.
 */
public class ProductPageReq extends CursorPageReq {

    private @Nullable Boolean active;

    private @Nullable UUID categoryId;

    @Size(max = MAX_SKU_LENGTH)
    private @Nullable String sku;

    @Size(max = MAX_BARCODE_LENGTH)
    private @Nullable String barcode;

    /**
     * Returns whether to list only active or only inactive products.
     *
     * @return the {@code active}, or {@code null} for both
     */
    public @Nullable Boolean getActive() {
        return active;
    }

    /**
     * Sets whether to list only active or only inactive products.
     *
     * @param active the state, or {@code null} for both
     */
    public void setActive(@Nullable Boolean active) {
        this.active = active;
    }

    /**
     * Returns the only category to list.
     *
     * @return the {@code categoryId}, or {@code null} for every category
     */
    public @Nullable UUID getCategoryId() {
        return categoryId;
    }

    /**
     * Sets the only category to list.
     *
     * @param categoryId the category, or {@code null} for every category
     */
    public void setCategoryId(@Nullable UUID categoryId) {
        this.categoryId = categoryId;
    }

    /**
     * Returns the SKU to look up, ignoring case and accents.
     *
     * @return the {@code sku}, or {@code null} for every product
     */
    public @Nullable String getSku() {
        return sku;
    }

    /**
     * Sets the SKU to look up, ignoring case and accents.
     *
     * @param sku the SKU, or {@code null} for every product
     */
    public void setSku(@Nullable String sku) {
        this.sku = sku;
    }

    /**
     * Returns the barcode to look up, e.g. one just scanned.
     *
     * @return the {@code barcode}, or {@code null} for every product
     */
    public @Nullable String getBarcode() {
        return barcode;
    }

    /**
     * Sets the barcode to look up.
     *
     * @param barcode the barcode, or {@code null} for every product
     */
    public void setBarcode(@Nullable String barcode) {
        this.barcode = barcode;
    }
}
