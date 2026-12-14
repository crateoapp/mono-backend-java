package com.crateo.inventory.core.service.category;

import com.crateo.inventory.core.model.category.CategoryEdit;
import com.crateo.inventory.core.model.category.CategoryListQuery;
import com.crateo.inventory.core.model.category.CategoryStatusChange;
import com.crateo.inventory.core.model.category.NewCategory;
import com.crateo.inventory.core.model.category.StoredCategory;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.page.CursorPage;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Creates, lists and changes a business's product categories.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface CategoryService {

    /**
     * Adds an active category with a new UUIDv7 and the name trimmed, each run of whitespace in it made one space, in
     * one {@code @InventoryTransactional} transaction. The caller must already run in
     * {@code newCategory.businessId()}'s {@code TenantContext}.
     *
     * @param newCategory the business, the user and the name
     * @return the category at its first version
     * @throws ConstraintViolationException when {@code newCategory} is null or invalid
     * @throws CrateoException              with {@code COMMON_CONFLICT} when the business already has a category of
     *                                      that name, ignoring case and accents
     */
    StoredCategory create(@NotNull @Valid NewCategory newCategory);

    /**
     * Returns one page of the current tenant's categories, by creation in the page request's direction, in a
     * read-only {@code @InventoryTransactional} transaction.
     *
     * @param query the filter and the page asked for
     * @return the page
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when the cursor is not one this list
     *                                      returned, or was read in the other direction
     */
    CursorPage<StoredCategory> list(@NotNull @Valid CategoryListQuery query);

    /**
     * Renames category {@code edit.categoryId()} to the name normalized as {@code create} does, in one
     * {@code @InventoryTransactional} transaction, only if it is still at {@code edit.version()}.
     *
     * @param edit the category, the version read, the user and the name
     * @return the category at its new version
     * @throws ConstraintViolationException when {@code edit} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current tenant has no such
     *                                      category; with {@code COMMON_CONFLICT} when it changed since
     *                                      {@code edit.version()}, or another category has the name
     */
    StoredCategory update(@NotNull @Valid CategoryEdit edit);

    /**
     * Deactivates or reactivates category {@code change.categoryId()} in one {@code @InventoryTransactional}
     * transaction, only if it is still at {@code change.version()}. Its products keep it either way; an inactive
     * category only can't be given to a product. A category already in the asked state is returned as it is.
     *
     * @param change the category, the version read, the user and the new state
     * @return the category, at its new version if it changed
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current tenant has no such
     *                                      category; with {@code COMMON_CONFLICT} when it changed since
     *                                      {@code change.version()}
     */
    StoredCategory changeStatus(@NotNull @Valid CategoryStatusChange change);
}
