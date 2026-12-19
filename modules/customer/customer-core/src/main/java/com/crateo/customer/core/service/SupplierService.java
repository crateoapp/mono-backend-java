package com.crateo.customer.core.service;

import com.crateo.customer.api.dto.query.SuppliersQuery;
import com.crateo.customer.api.dto.result.SuppliersResult;
import com.crateo.customer.core.model.NewSupplier;
import com.crateo.customer.core.model.StoredSupplier;
import com.crateo.customer.core.model.SupplierEdit;
import com.crateo.customer.core.model.SupplierListQuery;
import com.crateo.customer.core.model.SupplierStatusChange;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.page.CursorPage;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

/**
 * Creates, lists, changes and reads suppliers, the businesses a distributor buys from.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface SupplierService {

    /**
     * Adds an active supplier with a new UUIDv7 in one {@code @CustomerTransactional} transaction. The caller must
     * already run in {@code newSupplier.businessId()}'s {@code TenantContext}.
     *
     * @param newSupplier the business, the user and the details
     * @return the supplier at its first version
     * @throws ConstraintViolationException when {@code newSupplier} is null or invalid
     * @throws CrateoException              with {@code COMMON_CONFLICT} when the business already has a supplier of
     *                                      that name, ignoring case and accents
     */
    StoredSupplier create(@NotNull @Valid NewSupplier newSupplier);

    /**
     * Returns supplier {@code supplierId} of the current tenant in a read-only {@code @CustomerTransactional}
     * transaction.
     *
     * @param supplierId the supplier
     * @return the supplier
     * @throws ConstraintViolationException when {@code supplierId} is null
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current tenant has no such supplier
     */
    StoredSupplier get(@NotNull UUID supplierId);

    /**
     * Returns one page of the current tenant's suppliers, by creation in the page request's direction, in a read-only
     * {@code @CustomerTransactional} transaction.
     *
     * @param query the filters and the page asked for
     * @return the page
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when the cursor is not one this list
     *                                      returned, or was read in the other direction
     */
    CursorPage<StoredSupplier> list(@NotNull @Valid SupplierListQuery query);

    /**
     * Replaces the details of supplier {@code edit.supplierId()} in one {@code @CustomerTransactional} transaction,
     * only if it is still at {@code edit.version()}.
     *
     * @param edit the supplier, the version read, the user and the new details
     * @return the supplier at its new version
     * @throws ConstraintViolationException when {@code edit} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current tenant has no such
     *                                      supplier; with {@code COMMON_CONFLICT} when it changed since
     *                                      {@code edit.version()}, or another supplier has the name
     */
    StoredSupplier update(@NotNull @Valid SupplierEdit edit);

    /**
     * Deactivates or reactivates supplier {@code change.supplierId()} in one {@code @CustomerTransactional}
     * transaction, only if it is still at {@code change.version()}. A supplier already in the asked state is returned
     * as it is.
     *
     * @param change the supplier, the version read, the user and the new state
     * @return the supplier, at its new version if it changed
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current tenant has no such
     *                                      supplier; with {@code COMMON_CONFLICT} when it changed since
     *                                      {@code change.version()}
     */
    StoredSupplier changeStatus(@NotNull @Valid SupplierStatusChange change);

    /**
     * Returns which of {@code query.supplierIds()} are suppliers of the current tenant, active or not, in one query
     * in a read-only {@code @CustomerTransactional} transaction. The caller must already run in
     * {@code TenantContext.callAs(query.businessId())}.
     *
     * @param query the business and the IDs to look up
     * @return the matching suppliers, possibly none
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws IllegalStateException        when no tenant scope is active
     */
    SuppliersResult find(@NotNull @Valid SuppliersQuery query);
}
