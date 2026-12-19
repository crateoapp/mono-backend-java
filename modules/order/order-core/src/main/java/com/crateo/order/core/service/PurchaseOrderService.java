package com.crateo.order.core.service;

import com.crateo.order.core.model.NewPurchaseOrder;
import com.crateo.order.core.model.PurchaseOrderEdit;
import com.crateo.order.core.model.PurchaseOrderListQuery;
import com.crateo.order.core.model.PurchaseOrderStatusChange;
import com.crateo.order.core.model.StoredPurchaseOrder;
import com.crateo.order.core.model.StoredPurchaseOrderDetail;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.page.CursorPage;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

/**
 * Writes, sends, cancels, lists and reads purchase orders, the orders a distributor places with its suppliers. A
 * write first checks the supplier with CustomerModule and the products with InventoryModule, outside any transaction,
 * then saves in one short transaction through {@code PurchaseOrderStore}. The caller must already run in the
 * business's {@code TenantContext}. Amounts are in kobo, VAT is worked out per line and rounded half-even to the kobo,
 * and unit costs exclude VAT.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface PurchaseOrderService {

    /**
     * Saves a new draft order to {@code request.supplierId()}, numbered {@code PO-nnnnnn}, with its lines priced and
     * totalled. Idempotent: a repeat with the same {@code request.idempotencyKey()} and an equal request returns the
     * first result.
     *
     * @param request the business, the user, the key, the supplier, the notes and the lines
     * @return the order with its lines at its first version
     * @throws ConstraintViolationException when {@code request} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when a product and unit repeat, the
     *                                      supplier is unknown or inactive, a product is unknown or inactive, a unit
     *                                      is not an active unit of its product, or an amount overflows; with
     *                                      {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was used for a
     *                                      different request
     */
    StoredPurchaseOrderDetail create(@NotNull @Valid NewPurchaseOrder request);

    /**
     * Replaces the supplier, notes and lines of draft {@code edit.purchaseOrderId()}, only if it is still at
     * {@code edit.version()}; the number is kept and the lines are priced and totalled again.
     *
     * @param edit the order, the version read, the user, the supplier, the notes and the lines
     * @return the order with its lines at its new version
     * @throws ConstraintViolationException when {@code edit} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} for the reasons of {@code create};
     *                                      with {@code COMMON_NOT_FOUND} when the current business has no such order;
     *                                      with {@code COMMON_CONFLICT} when it is not a draft, or changed since
     *                                      {@code edit.version()}
     */
    StoredPurchaseOrderDetail update(@NotNull @Valid PurchaseOrderEdit edit);

    /**
     * Returns order {@code purchaseOrderId} of the current business with its lines.
     *
     * @param purchaseOrderId the order
     * @return the order with its lines
     * @throws ConstraintViolationException when {@code purchaseOrderId} is null
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current business has no such order
     */
    StoredPurchaseOrderDetail get(@NotNull UUID purchaseOrderId);

    /**
     * Returns one page of the current business's orders, without their lines, by creation in the page request's
     * direction.
     *
     * @param query the filters and the page asked for
     * @return the page
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when the cursor is not one this list
     *                                      returned, or was read in the other direction
     */
    CursorPage<StoredPurchaseOrder> list(@NotNull @Valid PurchaseOrderListQuery query);

    /**
     * Sends draft {@code change.purchaseOrderId()} to its supplier, only if it is still at {@code change.version()},
     * and publishes {@code PurchaseOrderSent}. An order already sent is returned as it is.
     *
     * @param change the order, the version read and the user
     * @return the order with its lines, at its new version if it changed
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current business has no such order;
     *                                      with {@code COMMON_CONFLICT} when it is cancelled, or changed since
     *                                      {@code change.version()}
     */
    StoredPurchaseOrderDetail send(@NotNull @Valid PurchaseOrderStatusChange change);

    /**
     * Cancels draft or sent order {@code change.purchaseOrderId()}, only if it is still at {@code change.version()},
     * and publishes {@code PurchaseOrderCancelled}. An order already cancelled is returned as it is.
     *
     * @param change the order, the version read and the user
     * @return the order with its lines, at its new version if it changed
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current business has no such order;
     *                                      with {@code COMMON_CONFLICT} when changed since {@code change.version()}
     */
    StoredPurchaseOrderDetail cancel(@NotNull @Valid PurchaseOrderStatusChange change);
}
