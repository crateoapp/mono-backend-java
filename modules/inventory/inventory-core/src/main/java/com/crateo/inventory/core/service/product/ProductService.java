package com.crateo.inventory.core.service.product;

import com.crateo.inventory.api.dto.query.ProductsQuery;
import com.crateo.inventory.api.dto.result.FindProductsResult;
import com.crateo.inventory.core.model.product.NewProduct;
import com.crateo.inventory.core.model.product.ProductEdit;
import com.crateo.inventory.core.model.product.ProductListQuery;
import com.crateo.inventory.core.model.product.ProductStatusChange;
import com.crateo.inventory.core.model.product.StoredProduct;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.page.CursorPage;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

/**
 * Creates, reads, lists and changes a business's products with their units. SKUs and names are stored trimmed with
 * single spaces, barcodes without whitespace, unit names trimmed with single spaces. Products are never deleted.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface ProductService {

    /**
     * Adds an active product in {@code DEFAULT_CURRENCY} with its base unit and pack units, each with a new UUIDv7,
     * in one {@code @InventoryTransactional} transaction. A missing cost is stored as 0. The caller must already run
     * in {@code newProduct.businessId()}'s {@code TenantContext}.
     *
     * @param newProduct the business, the user, the details, the cost and the units
     * @return the product at its first version
     * @throws ConstraintViolationException when {@code newProduct} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when the category is missing or
     *                                      inactive; with {@code COMMON_CONFLICT} when another product has the SKU
     *                                      (ignoring case and accents) or the barcode
     */
    StoredProduct create(@NotNull @Valid NewProduct newProduct);

    /**
     * Returns product {@code productId} of the current tenant with its units, in a read-only
     * {@code @InventoryTransactional} transaction.
     *
     * @param productId the product
     * @return the product
     * @throws ConstraintViolationException when {@code productId} is null
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current tenant has no such product
     */
    StoredProduct get(@NotNull UUID productId);

    /**
     * Returns one page of the current tenant's products with their units, by creation in the page request's
     * direction, in a read-only {@code @InventoryTransactional} transaction. The SKU and barcode filters are
     * normalized as stored; a blank one matches every product.
     *
     * @param query the filters and the page asked for
     * @return the page
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when the cursor is not one this list
     *                                      returned, or was read in the other direction
     */
    CursorPage<StoredProduct> list(@NotNull @Valid ProductListQuery query);

    /**
     * Replaces product {@code edit.productId()}'s details and, when {@code edit.costPrice()} is given and differs,
     * its cost, logging the old and new cost, in one {@code @InventoryTransactional} transaction, only if it is still
     * at {@code edit.version()}. A new category must be active; a product keeps a category deactivated since.
     *
     * @param edit the product, the version read, the user, the details and the cost
     * @return the product at its new version
     * @throws ConstraintViolationException when {@code edit} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current tenant has no such product;
     *                                      with {@code COMMON_VALIDATION_FAILED} when a new category is missing or
     *                                      inactive; with {@code COMMON_CONFLICT} when it changed since
     *                                      {@code edit.version()}, or another product has the SKU or the barcode
     */
    StoredProduct update(@NotNull @Valid ProductEdit edit);

    /**
     * Deactivates or reactivates product {@code change.productId()} in one {@code @InventoryTransactional}
     * transaction, only if it is still at {@code change.version()}. A product already in the asked state is returned
     * as it is.
     *
     * @param change the product, the version read, the user and the new state
     * @return the product, at its new version if it changed
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current tenant has no such product;
     *                                      with {@code COMMON_CONFLICT} when it changed since
     *                                      {@code change.version()}
     */
    StoredProduct changeStatus(@NotNull @Valid ProductStatusChange change);

    /**
     * Returns which of {@code query.productIds()} are products of the current tenant, active or not, each with its
     * units, in one query in a read-only {@code @InventoryTransactional} transaction. The caller must already run in
     * {@code TenantContext.callAs(query.businessId())}.
     *
     * @param query the business and the IDs to look up
     * @return the matching products, possibly none
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws IllegalStateException        when no tenant scope is active
     */
    FindProductsResult find(@NotNull @Valid ProductsQuery query);
}
