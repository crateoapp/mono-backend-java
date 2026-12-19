package com.crateo.order.core.service.impl;

import static com.crateo.order.core.OrderTestFixtures.NOTES;
import static com.crateo.order.core.OrderTestFixtures.draft;
import static com.crateo.order.core.OrderTestFixtures.lineInput;
import static com.crateo.order.core.OrderTestFixtures.purchaseOrder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.order.core.component.PurchaseOrderReferences;
import com.crateo.order.core.model.NewPurchaseOrder;
import com.crateo.order.core.model.PurchaseOrderDraft;
import com.crateo.order.core.model.PurchaseOrderEdit;
import com.crateo.order.core.model.PurchaseOrderLineInput;
import com.crateo.order.core.model.PurchaseOrderListQuery;
import com.crateo.order.core.model.PurchaseOrderStatusChange;
import com.crateo.order.core.model.StoredPurchaseOrder;
import com.crateo.order.core.model.StoredPurchaseOrderDetail;
import com.crateo.order.core.service.PurchaseOrderStore;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code PurchaseOrderServiceImpl}: writes resolve their references and hand the result to the store;
 * reads and status changes go straight to it.
 */
class PurchaseOrderServiceImplTest {

    private static final long VERSION = 2L;

    private final PurchaseOrderReferences references = mock(PurchaseOrderReferences.class);
    private final PurchaseOrderStore store = mock(PurchaseOrderStore.class);
    private final PurchaseOrderServiceImpl service = new PurchaseOrderServiceImpl(references, store);

    private final UUID businessId = Ids.newId();
    private final UUID userId = Ids.newId();
    private final UUID supplierId = Ids.newId();
    private final UUID orderId = Ids.newId();
    private final PurchaseOrderDraft draft = draft(supplierId);
    private final StoredPurchaseOrderDetail detail = StoredPurchaseOrderDetail.from(purchaseOrder(businessId));

    /**
     * Verifies a create resolves the request's supplier, notes and lines, and stores the resolved draft.
     */
    @Test
    void createResolvesThenStores() {
        List<PurchaseOrderLineInput> lines = List.of(lineInput());
        NewPurchaseOrder request = new NewPurchaseOrder(businessId, userId, IdempotencyKey.of(Ids.newId()),
                supplierId, NOTES, lines);
        when(references.resolve(businessId, supplierId, NOTES, lines)).thenReturn(draft);
        when(store.insert(request, draft)).thenReturn(detail);

        assertThat(service.create(request)).isSameAs(detail);
    }

    /**
     * Verifies an update resolves the edit's supplier, notes and lines in the edit's business, and stores the resolved
     * draft.
     */
    @Test
    void updateResolvesThenStores() {
        List<PurchaseOrderLineInput> lines = List.of(lineInput());
        PurchaseOrderEdit edit = new PurchaseOrderEdit(businessId, orderId, VERSION, userId, supplierId, NOTES, lines);
        when(references.resolve(businessId, supplierId, NOTES, lines)).thenReturn(draft);
        when(store.replace(edit, draft)).thenReturn(detail);

        assertThat(service.update(edit)).isSameAs(detail);
    }

    /**
     * Verifies get, list, send and cancel return what the store returns.
     */
    @Test
    void delegatesTheRest() {
        PurchaseOrderListQuery query = new PurchaseOrderListQuery(null, null, null, null, CursorPageRequest.first());
        CursorPage<StoredPurchaseOrder> page = CursorPage.last(List.of(detail.order()));
        PurchaseOrderStatusChange change = new PurchaseOrderStatusChange(orderId, VERSION, userId);
        when(store.get(orderId)).thenReturn(detail);
        when(store.list(query)).thenReturn(page);
        when(store.send(change)).thenReturn(detail);
        when(store.cancel(change)).thenReturn(detail);

        assertThat(service.get(orderId)).isSameAs(detail);
        assertThat(service.list(query)).isSameAs(page);
        assertThat(service.send(change)).isSameAs(detail);
        assertThat(service.cancel(change)).isSameAs(detail);
    }
}
