package com.crateo.order.core.service.impl;

import static com.crateo.order.core.constant.OrderConstants.ORDER_COMMAND_IDEMPOTENCY;
import static com.crateo.order.core.constant.OrderConstants.ORDER_OUTBOX_WRITER;
import static com.crateo.order.core.constant.PurchaseOrderConstants.DETAIL_PO_CHANGED;
import static com.crateo.order.core.constant.PurchaseOrderConstants.DETAIL_PO_NOT_FOUND;
import static com.crateo.order.core.constant.PurchaseOrderConstants.OPERATION_CREATE_PURCHASE_ORDER;
import static com.crateo.platform.contracts.money.MoneyConstants.DEFAULT_CURRENCY;

import com.crateo.order.api.event.PurchaseOrderCancelled;
import com.crateo.order.api.event.PurchaseOrderSent;
import com.crateo.order.core.component.PurchaseOrderNumbers;
import com.crateo.order.core.config.OrderTransactional;
import com.crateo.order.core.entity.PurchaseOrder;
import com.crateo.order.core.enums.PurchaseOrderStatus;
import com.crateo.order.core.model.NewPurchaseOrder;
import com.crateo.order.core.model.PurchaseOrderDraft;
import com.crateo.order.core.model.PurchaseOrderEdit;
import com.crateo.order.core.model.PurchaseOrderListQuery;
import com.crateo.order.core.model.PurchaseOrderStatusChange;
import com.crateo.order.core.model.StoredPurchaseOrder;
import com.crateo.order.core.model.StoredPurchaseOrderDetail;
import com.crateo.order.core.repo.PurchaseOrderRepo;
import com.crateo.order.core.repo.specs.PurchaseOrderSpecs;
import com.crateo.order.core.service.PurchaseOrderStore;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.money.Money;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.outbox.OutboxWriter;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.IdRange;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

/**
 * The {@code PurchaseOrderStore} implementation; its behaviour, constraints and method documentation live on the
 * interface. A create takes the number last, so the counter row is locked for the shortest time; a send or cancel
 * writes its event in the same transaction as the status change.
 */
@Service
public class PurchaseOrderStoreImpl implements PurchaseOrderStore {

    private static final Logger log = LoggerFactory.getLogger(PurchaseOrderStoreImpl.class);

    private final Clock clock;
    private final PurchaseOrderRepo purchaseOrderRepo;
    private final PurchaseOrderNumbers purchaseOrderNumbers;
    private final CommandIdempotency commandIdempotency;
    private final OutboxWriter outboxWriter;

    /**
     * Creates the service.
     *
     * @param clock                the clock that stamps each change
     * @param purchaseOrderRepo    the order rows
     * @param purchaseOrderNumbers hands out the order numbers
     * @param commandIdempotency   the order module's command idempotency
     * @param outboxWriter         the order module's outbox
     */
    public PurchaseOrderStoreImpl(
            Clock clock,
            PurchaseOrderRepo purchaseOrderRepo,
            PurchaseOrderNumbers purchaseOrderNumbers,
            @Qualifier(ORDER_COMMAND_IDEMPOTENCY) CommandIdempotency commandIdempotency,
            @Qualifier(ORDER_OUTBOX_WRITER) OutboxWriter outboxWriter
    ) {
        this.clock = clock;
        this.purchaseOrderRepo = purchaseOrderRepo;
        this.purchaseOrderNumbers = purchaseOrderNumbers;
        this.commandIdempotency = commandIdempotency;
        this.outboxWriter = outboxWriter;
    }

    @Override
    @OrderTransactional
    public StoredPurchaseOrderDetail insert(NewPurchaseOrder request, PurchaseOrderDraft draft) {
        return commandIdempotency.call(OPERATION_CREATE_PURCHASE_ORDER, request.idempotencyKey(), request,
                StoredPurchaseOrderDetail.class, () -> create(request, draft));
    }

    @Override
    @OrderTransactional
    public StoredPurchaseOrderDetail replace(PurchaseOrderEdit edit, PurchaseOrderDraft draft) {
        PurchaseOrder order = currentAt(edit.purchaseOrderId(), edit.version());
        order.replaceDraft(draft, edit.updatedBy(), clock.instant());
        flush(order, edit.version());
        log.info("Saved purchase order {} ({}) as version {} by user {}", order.getId(), order.getPoNumber(),
                order.getVersion(), edit.updatedBy());
        return StoredPurchaseOrderDetail.from(order);
    }

    @Override
    @OrderTransactional(readOnly = true)
    public StoredPurchaseOrderDetail get(UUID purchaseOrderId) {
        return StoredPurchaseOrderDetail.from(find(purchaseOrderId));
    }

    @Override
    @OrderTransactional(readOnly = true)
    public CursorPage<StoredPurchaseOrder> list(PurchaseOrderListQuery query) {
        CursorPageRequest pageRequest = query.pageRequest();
        IdRange range = IdCursors.bounds(pageRequest);
        Specification<PurchaseOrder> filter = PurchaseOrderSpecs.page(range, query);
        List<PurchaseOrder> fetched = purchaseOrderRepo.findBy(filter, page -> page
                .sortBy(IdCursors.sort(pageRequest))
                .limit(pageRequest.fetchSize())
                .all());
        CursorPage<PurchaseOrder> rows = IdCursors.page(fetched, pageRequest, PurchaseOrder::getId);
        return CursorPage.of(rows.items().stream().map(StoredPurchaseOrder::from).toList(), rows.nextCursor());
    }

    @Override
    @OrderTransactional
    public StoredPurchaseOrderDetail send(PurchaseOrderStatusChange change) {
        PurchaseOrder order = find(change.purchaseOrderId());
        if (order.getStatus() == PurchaseOrderStatus.SENT) {
            return StoredPurchaseOrderDetail.from(order);
        }
        requireVersion(order, change.version());
        order.send(change.updatedBy(), clock.instant());
        flush(order, change.version());
        outboxWriter.write(new PurchaseOrderSent(order.getId(), order.getPoNumber(), order.getSupplierId(),
                totalOf(order)), order.getVersion());
        log.info("Sent purchase order {} ({}) as version {} by user {}", order.getId(), order.getPoNumber(),
                order.getVersion(), change.updatedBy());
        return StoredPurchaseOrderDetail.from(order);
    }

    @Override
    @OrderTransactional
    public StoredPurchaseOrderDetail cancel(PurchaseOrderStatusChange change) {
        PurchaseOrder order = find(change.purchaseOrderId());
        if (order.getStatus() == PurchaseOrderStatus.CANCELLED) {
            return StoredPurchaseOrderDetail.from(order);
        }
        requireVersion(order, change.version());
        order.cancel(change.updatedBy(), clock.instant());
        flush(order, change.version());
        outboxWriter.write(new PurchaseOrderCancelled(order.getId(), order.getPoNumber(), order.getSupplierId()),
                order.getVersion());
        log.info("Cancelled purchase order {} ({}) as version {} by user {}", order.getId(), order.getPoNumber(),
                order.getVersion(), change.updatedBy());
        return StoredPurchaseOrderDetail.from(order);
    }

    /**
     * Saves a new draft numbered from the business's counter, the last step before the commit.
     *
     * @param request the business, the user and what was asked for
     * @param draft   the supplier, notes and lines
     * @return the order with its lines
     */
    private StoredPurchaseOrderDetail create(NewPurchaseOrder request, PurchaseOrderDraft draft) {
        UUID orderId = Ids.newId();
        PurchaseOrder order = new PurchaseOrder(orderId, clock.instant(), request.createdBy(), request.businessId(),
                purchaseOrderNumbers.next(request.businessId()), DEFAULT_CURRENCY.getCurrencyCode(), draft);
        purchaseOrderRepo.saveAndFlush(order);
        log.info("Created purchase order {} ({}) for business {} by user {}", orderId, order.getPoNumber(),
                request.businessId(), request.createdBy());
        return StoredPurchaseOrderDetail.from(order);
    }

    /**
     * Reads order {@code purchaseOrderId} of the current business with its lines.
     *
     * @param purchaseOrderId the order
     * @return the order
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when the business has no such order
     */
    private PurchaseOrder find(UUID purchaseOrderId) {
        return purchaseOrderRepo.findWithLinesById(purchaseOrderId)
                .orElseThrow(() -> new CrateoException(CommonErrorCode.NOT_FOUND,
                        String.format(DETAIL_PO_NOT_FOUND, purchaseOrderId)));
    }

    /**
     * Reads order {@code purchaseOrderId} with its lines, refusing it unless still at {@code version}.
     *
     * @param purchaseOrderId the order
     * @param version         the version the caller read
     * @return the order
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when the business has no such order; with
     *                         {@code COMMON_CONFLICT} when its version differs
     */
    private PurchaseOrder currentAt(UUID purchaseOrderId, long version) {
        PurchaseOrder order = find(purchaseOrderId);
        requireVersion(order, version);
        return order;
    }

    /**
     * Checks that {@code order} is still at {@code version}.
     *
     * @param order   the order
     * @param version the version the caller read
     * @throws CrateoException with {@code COMMON_CONFLICT} when its version differs
     */
    private static void requireVersion(PurchaseOrder order, long version) {
        if (order.getVersion() != version) {
            throw changed(order.getId(), version, null);
        }
    }

    /**
     * Writes {@code order}'s change, turning a concurrent change into {@code COMMON_CONFLICT}.
     *
     * @param order   the changed order
     * @param version the version the caller read
     * @throws CrateoException with {@code COMMON_CONFLICT} when another change got in first
     */
    private void flush(PurchaseOrder order, long version) {
        try {
            purchaseOrderRepo.flush();
        } catch (OptimisticLockingFailureException e) {
            throw changed(order.getId(), version, e);
        }
    }

    /**
     * Returns {@code order}'s total as money.
     *
     * @param order the order
     * @return the total in its currency
     */
    private static Money totalOf(PurchaseOrder order) {
        return Money.of(order.getTotalMinor(), order.getCurrency());
    }

    /**
     * Returns the error for a change made on top of an older version.
     *
     * @param purchaseOrderId the order
     * @param version         the version the caller read
     * @param cause           the optimistic-lock failure, if one showed it
     * @return the {@code COMMON_CONFLICT} error
     */
    private static CrateoException changed(UUID purchaseOrderId, long version, @Nullable Throwable cause) {
        return new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_PO_CHANGED, purchaseOrderId,
                version), cause);
    }
}
