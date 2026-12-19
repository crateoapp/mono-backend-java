package com.crateo.order.core.service;

import com.crateo.order.core.model.NewPurchaseOrder;
import com.crateo.order.core.model.PurchaseOrderDraft;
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
 * The database side of purchase orders: each method is one short {@code @OrderTransactional} transaction. It checks no
 * other module, so {@code PurchaseOrderService} resolves suppliers and products first, outside any transaction. The
 * caller must already run in the business's {@code TenantContext}.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface PurchaseOrderStore {

    /**
     * Saves {@code draft} as a new draft order numbered {@code PO-nnnnnn} in {@code request.businessId()}, in
     * {@code NGN}. Idempotent: a repeat with the same {@code request.idempotencyKey()} and an equal request returns
     * the first result.
     *
     * @param request the business, the user, the key and what was asked for
     * @param draft   the supplier, notes and lines {@code request} resolved to
     * @return the order with its lines at its first version
     * @throws ConstraintViolationException when an argument is null or invalid
     * @throws CrateoException              with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was used for a
     *                                      different request; with {@code COMMON_VALIDATION_FAILED} when an amount
     *                                      overflows
     */
    StoredPurchaseOrderDetail insert(
            @NotNull @Valid NewPurchaseOrder request,
            @NotNull @Valid PurchaseOrderDraft draft
    );

    /**
     * Replaces the supplier, notes and lines of draft {@code edit.purchaseOrderId()} with {@code draft}, only if it is
     * still at {@code edit.version()}.
     *
     * @param edit  the order, the version read, the user, and what was asked for
     * @param draft the supplier, notes and lines {@code edit} resolved to
     * @return the order with its lines at its new version
     * @throws ConstraintViolationException when an argument is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current business has no such order;
     *                                      with {@code COMMON_CONFLICT} when it is not a draft, or changed since
     *                                      {@code edit.version()}; with {@code COMMON_VALIDATION_FAILED} when an
     *                                      amount overflows
     */
    StoredPurchaseOrderDetail replace(
            @NotNull @Valid PurchaseOrderEdit edit,
            @NotNull @Valid PurchaseOrderDraft draft
    );

    /**
     * Returns order {@code purchaseOrderId} of the current business with its lines, in a read-only transaction.
     *
     * @param purchaseOrderId the order
     * @return the order with its lines
     * @throws ConstraintViolationException when {@code purchaseOrderId} is null
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current business has no such order
     */
    StoredPurchaseOrderDetail get(@NotNull UUID purchaseOrderId);

    /**
     * Returns one page of the current business's orders, without their lines, by creation in the page request's
     * direction, in a read-only transaction.
     *
     * @param query the filters and the page asked for
     * @return the page
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when the cursor is not one this list
     *                                      returned, or was read in the other direction
     */
    CursorPage<StoredPurchaseOrder> list(@NotNull @Valid PurchaseOrderListQuery query);

    /**
     * Sends draft {@code change.purchaseOrderId()} to its supplier and writes {@code PurchaseOrderSent} to the outbox
     * in the same transaction. An order already sent is returned as it is.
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
     * Cancels draft or sent order {@code change.purchaseOrderId()} and writes {@code PurchaseOrderCancelled} to the
     * outbox in the same transaction. An order already cancelled is returned as it is.
     *
     * @param change the order, the version read and the user
     * @return the order with its lines, at its new version if it changed
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current business has no such order;
     *                                      with {@code COMMON_CONFLICT} when changed since {@code change.version()}
     */
    StoredPurchaseOrderDetail cancel(@NotNull @Valid PurchaseOrderStatusChange change);
}
