package com.crateo.order.core.service.impl;

import static com.crateo.order.core.OrderTestFixtures.CLOCK;
import static com.crateo.order.core.OrderTestFixtures.CURRENCY;
import static com.crateo.order.core.OrderTestFixtures.NOW;
import static com.crateo.order.core.OrderTestFixtures.PO_NUMBER;
import static com.crateo.order.core.OrderTestFixtures.assertFailsWith;
import static com.crateo.order.core.OrderTestFixtures.draft;
import static com.crateo.order.core.OrderTestFixtures.lineInput;
import static com.crateo.order.core.OrderTestFixtures.purchaseOrder;
import static com.crateo.order.core.OrderTestFixtures.resolvedLine;
import static com.crateo.order.core.constant.PurchaseOrderConstants.OPERATION_CREATE_PURCHASE_ORDER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.order.api.event.PurchaseOrderCancelled;
import com.crateo.order.api.event.PurchaseOrderSent;
import com.crateo.order.core.component.PurchaseOrderNumbers;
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
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.money.Money;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.tax.VatClass;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.outbox.OutboxWriter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

/**
 * Unit tests for {@code PurchaseOrderStoreImpl} with its collaborators mocked: the create runs once under its
 * idempotency key and numbers the order, edits and status changes check the version, a send or cancel writes its
 * event, and a concurrent change becomes a conflict.
 */
class PurchaseOrderStoreImplTest {

    private static final long VERSION = 0L;
    private static final long STALE_VERSION = 5L;
    private static final int PAGE_SIZE = 1;

    private final PurchaseOrderRepo repo = mock(PurchaseOrderRepo.class);
    private final PurchaseOrderNumbers numbers = mock(PurchaseOrderNumbers.class);
    private final CommandIdempotency idempotency = mock(CommandIdempotency.class);
    private final OutboxWriter outbox = mock(OutboxWriter.class);
    private final PurchaseOrderStoreImpl store = new PurchaseOrderStoreImpl(CLOCK, repo, numbers, idempotency, outbox);

    private final UUID businessId = Ids.newId();
    private final UUID userId = Ids.newId();
    private final UUID supplierId = Ids.newId();
    private final PurchaseOrder order = purchaseOrder(businessId);
    private final UUID orderId = order.getId();

    /**
     * Verifies an insert runs the create under the key, takes the next number, saves the order with its draft's lines
     * and returns it with its lines.
     */
    @Test
    @SuppressWarnings("unchecked")
    void insertsANumberedDraftOnce() {
        IdempotencyKey key = IdempotencyKey.of(Ids.newId());
        NewPurchaseOrder request = new NewPurchaseOrder(businessId, userId, key, supplierId, null,
                List.of(lineInput()));
        when(numbers.next(businessId)).thenReturn(PO_NUMBER);
        when(idempotency.call(eq(OPERATION_CREATE_PURCHASE_ORDER), eq(key), eq(request),
                eq(StoredPurchaseOrderDetail.class), any(Supplier.class)))
                .thenAnswer(call -> ((Supplier<StoredPurchaseOrderDetail>) call.getArgument(4)).get());

        StoredPurchaseOrderDetail result = store.insert(request, draft(supplierId));

        ArgumentCaptor<PurchaseOrder> saved = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(repo).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getBusinessId()).isEqualTo(businessId);
        assertThat(saved.getValue().getCreatedBy()).isEqualTo(userId);
        assertThat(saved.getValue().getCurrency()).isEqualTo(CURRENCY);
        assertThat(saved.getValue().getStatus()).isEqualTo(PurchaseOrderStatus.DRAFT);
        assertThat(result.order().poNumber()).isEqualTo(PO_NUMBER);
        assertThat(result.order().createdAt()).isEqualTo(NOW);
        assertThat(result.lines()).hasSize(1);
    }

    /**
     * Verifies a replace swaps a draft's content in and returns it, once the version matches.
     */
    @Test
    void replacesADraft() {
        found();
        PurchaseOrderDraft replacement = new PurchaseOrderDraft(supplierId, "Other", null,
                List.of(resolvedLine(VatClass.EXEMPT), resolvedLine(VatClass.EXEMPT)));

        StoredPurchaseOrderDetail result = store.replace(edit(VERSION), replacement);

        verify(repo).flush();
        assertThat(result.order().supplierName()).isEqualTo("Other");
        assertThat(result.lines()).hasSize(2);
        assertThat(result.order().updatedBy()).isEqualTo(userId);
    }

    /**
     * Verifies a replace is refused as a conflict when the order is at another version, is not a draft, or another
     * change gets in first, and as not found when it does not exist.
     */
    @Test
    void refusesABadReplace() {
        found();
        assertFailsWith(() -> store.replace(edit(STALE_VERSION), draft(supplierId)), CommonErrorCode.CONFLICT);

        order.send(userId, NOW);
        assertFailsWith(() -> store.replace(edit(VERSION), draft(supplierId)), CommonErrorCode.CONFLICT);

        PurchaseOrder draftOrder = purchaseOrder(businessId);
        when(repo.findWithLinesById(draftOrder.getId())).thenReturn(Optional.of(draftOrder));
        doThrow(new ObjectOptimisticLockingFailureException(PurchaseOrder.class, draftOrder.getId()))
                .when(repo).flush();
        assertFailsWith(() -> store.replace(new PurchaseOrderEdit(businessId, draftOrder.getId(), VERSION, userId,
                supplierId, null, List.of(lineInput())), draft(supplierId)), CommonErrorCode.CONFLICT);

        when(repo.findWithLinesById(any())).thenReturn(Optional.empty());
        assertFailsWith(() -> store.replace(edit(VERSION), draft(supplierId)), CommonErrorCode.NOT_FOUND);
    }

    /**
     * Verifies get returns the order with its lines, and refuses an unknown one as not found.
     */
    @Test
    void getsAnOrder() {
        found();

        assertThat(store.get(orderId).order().id()).isEqualTo(orderId);

        when(repo.findWithLinesById(any())).thenReturn(Optional.empty());
        assertFailsWith(() -> store.get(Ids.newId()), CommonErrorCode.NOT_FOUND);
    }

    /**
     * Verifies a list returns the page's orders, with no cursor when nothing follows.
     */
    @Test
    void listsTheLastPage() {
        doReturn(List.of(order)).when(repo).findBy(any(Specification.class), any(Function.class));

        CursorPage<StoredPurchaseOrder> page = store.list(query(CursorPageRequest.first(PAGE_SIZE)));

        assertThat(page.items()).extracting(StoredPurchaseOrder::id).containsExactly(orderId);
        assertThat(page.nextCursor()).isNull();
    }

    /**
     * Verifies a list that fetched one row more than the page size trims it and returns a cursor.
     */
    @Test
    void listsAFullPageWithACursor() {
        PurchaseOrder extra = purchaseOrder(businessId);
        doReturn(List.of(order, extra)).when(repo).findBy(any(Specification.class), any(Function.class));

        CursorPage<StoredPurchaseOrder> page = store.list(query(CursorPageRequest.first(PAGE_SIZE)));

        assertThat(page.items()).extracting(StoredPurchaseOrder::id).containsExactly(orderId);
        assertThat(page.nextCursor()).isNotNull();
    }

    /**
     * Verifies a send marks a draft sent and writes {@code PurchaseOrderSent} with the order's total in the order's
     * currency.
     */
    @Test
    void sendsADraft() {
        found();

        StoredPurchaseOrderDetail result = store.send(change(VERSION));

        verify(repo).flush();
        assertThat(result.order().status()).isEqualTo(PurchaseOrderStatus.SENT);
        verify(outbox).write(new PurchaseOrderSent(orderId, PO_NUMBER, order.getSupplierId(),
                Money.of(order.getTotalMinor(), CURRENCY)), order.getVersion());
    }

    /**
     * Verifies sending an order already sent returns it as it is, with no change and no event, whatever version the
     * caller read.
     */
    @Test
    void sendingASentOrderChangesNothing() {
        order.send(userId, NOW);
        found();

        StoredPurchaseOrderDetail result = store.send(change(STALE_VERSION));

        assertThat(result.order().status()).isEqualTo(PurchaseOrderStatus.SENT);
        verify(repo, never()).flush();
        verify(outbox, never()).write(any(), anyLong());
    }

    /**
     * Verifies a send is refused as a conflict at another version, for a cancelled order, when another change gets in
     * first, and as not found for an unknown order; none of them writes an event.
     */
    @Test
    void refusesABadSend() {
        found();
        assertFailsWith(() -> store.send(change(STALE_VERSION)), CommonErrorCode.CONFLICT);

        doThrow(new ObjectOptimisticLockingFailureException(PurchaseOrder.class, orderId)).when(repo).flush();
        assertFailsWith(() -> store.send(change(VERSION)), CommonErrorCode.CONFLICT);

        PurchaseOrder cancelled = purchaseOrder(businessId);
        cancelled.cancel(userId, NOW);
        when(repo.findWithLinesById(cancelled.getId())).thenReturn(Optional.of(cancelled));
        assertFailsWith(() -> store.send(new PurchaseOrderStatusChange(cancelled.getId(), VERSION, userId)),
                CommonErrorCode.CONFLICT);

        when(repo.findWithLinesById(any())).thenReturn(Optional.empty());
        assertFailsWith(() -> store.send(change(VERSION)), CommonErrorCode.NOT_FOUND);
        verify(outbox, never()).write(any(), anyLong());
    }

    /**
     * Verifies a cancel of a draft and of a sent order each writes {@code PurchaseOrderCancelled}.
     */
    @Test
    void cancelsADraftAndASentOrder() {
        found();
        StoredPurchaseOrderDetail cancelledDraft = store.cancel(change(VERSION));
        PurchaseOrder sent = purchaseOrder(businessId);
        sent.send(userId, NOW);
        when(repo.findWithLinesById(sent.getId())).thenReturn(Optional.of(sent));
        StoredPurchaseOrderDetail cancelledSent = store.cancel(new PurchaseOrderStatusChange(sent.getId(), VERSION,
                userId));

        assertThat(cancelledDraft.order().status()).isEqualTo(PurchaseOrderStatus.CANCELLED);
        assertThat(cancelledSent.order().status()).isEqualTo(PurchaseOrderStatus.CANCELLED);
        verify(outbox).write(new PurchaseOrderCancelled(orderId, PO_NUMBER, order.getSupplierId()),
                order.getVersion());
        verify(outbox).write(new PurchaseOrderCancelled(sent.getId(), PO_NUMBER, sent.getSupplierId()),
                sent.getVersion());
    }

    /**
     * Verifies cancelling an order already cancelled returns it as it is, with no change and no event.
     */
    @Test
    void cancellingACancelledOrderChangesNothing() {
        order.cancel(userId, NOW);
        found();

        StoredPurchaseOrderDetail result = store.cancel(change(STALE_VERSION));

        assertThat(result.order().status()).isEqualTo(PurchaseOrderStatus.CANCELLED);
        verify(repo, never()).flush();
        verify(outbox, never()).write(any(), anyLong());
    }

    /**
     * Verifies a cancel is refused as a conflict at another version or when another change gets in first, and as not
     * found for an unknown order.
     */
    @Test
    void refusesABadCancel() {
        found();
        assertFailsWith(() -> store.cancel(change(STALE_VERSION)), CommonErrorCode.CONFLICT);

        doThrow(new ObjectOptimisticLockingFailureException(PurchaseOrder.class, orderId)).when(repo).flush();
        assertFailsWith(() -> store.cancel(change(VERSION)), CommonErrorCode.CONFLICT);

        when(repo.findWithLinesById(any())).thenReturn(Optional.empty());
        assertFailsWith(() -> store.cancel(change(VERSION)), CommonErrorCode.NOT_FOUND);
    }

    /**
     * Makes the repository return this test's order.
     */
    private void found() {
        when(repo.findWithLinesById(orderId)).thenReturn(Optional.of(order));
    }

    /**
     * Builds an edit of this test's order at {@code version}.
     *
     * @param version the version the caller read
     * @return the edit
     */
    private PurchaseOrderEdit edit(long version) {
        return new PurchaseOrderEdit(businessId, orderId, version, userId, supplierId, null, List.of(lineInput()));
    }

    /**
     * Builds a send or cancel request for this test's order at {@code version}.
     *
     * @param version the version the caller read
     * @return the request
     */
    private PurchaseOrderStatusChange change(long version) {
        return new PurchaseOrderStatusChange(orderId, version, userId);
    }

    /**
     * Builds an unfiltered list query for {@code pageRequest}.
     *
     * @param pageRequest the page asked for
     * @return the query
     */
    private static PurchaseOrderListQuery query(CursorPageRequest pageRequest) {
        return new PurchaseOrderListQuery(null, null, null, null, pageRequest);
    }
}
