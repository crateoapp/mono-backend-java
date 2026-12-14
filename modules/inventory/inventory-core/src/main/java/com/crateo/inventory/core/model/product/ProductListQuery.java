package com.crateo.inventory.core.model.product;

import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.page.CursorPageRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;

/**
 * Which of the current tenant's products to list, and the page. A {@code null} filter matches every product.
 *
 * @param active      only active or only inactive products
 * @param categoryId  only products in this category
 * @param sku         only the product with this SKU, ignoring case and accents
 * @param barcode     only the product with this barcode
 * @param pageRequest the page asked for
 */
public record ProductListQuery(
        @Nullable Boolean active,
        @Nullable UUID categoryId,
        @Nullable String sku,
        @Nullable String barcode,
        @NotNull @Valid CursorPageRequest pageRequest
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code pageRequest} is null
     */
    public ProductListQuery {
        Guards.requireNonNull(pageRequest, FIELD_PAGE_REQUEST);
    }

    /**
     * Returns this query with {@code sku} space-normalized and {@code barcode} without whitespace, as stored; a blank
     * one becomes {@code null}, which matches every product.
     *
     * @return the normalized query
     */
    public ProductListQuery normalized() {
        String storedSku = StringUtils.isBlank(sku) ? null : StringUtils.normalizeSpace(sku);
        String storedBarcode = StringUtils.isBlank(barcode) ? null : StringUtils.deleteWhitespace(barcode);
        return new ProductListQuery(active, categoryId, storedSku, storedBarcode, pageRequest);
    }
}
