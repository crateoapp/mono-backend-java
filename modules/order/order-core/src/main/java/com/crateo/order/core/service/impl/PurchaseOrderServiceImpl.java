package com.crateo.order.core.service.impl;

import com.crateo.order.core.component.PurchaseOrderReferences;
import com.crateo.order.core.model.NewPurchaseOrder;
import com.crateo.order.core.model.PurchaseOrderDraft;
import com.crateo.order.core.model.PurchaseOrderEdit;
import com.crateo.order.core.model.PurchaseOrderListQuery;
import com.crateo.order.core.model.PurchaseOrderStatusChange;
import com.crateo.order.core.model.StoredPurchaseOrder;
import com.crateo.order.core.model.StoredPurchaseOrderDetail;
import com.crateo.order.core.service.PurchaseOrderService;
import com.crateo.order.core.service.PurchaseOrderStore;
import com.crateo.platform.contracts.page.CursorPage;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * The {@code PurchaseOrderService} implementation; its behaviour, constraints and method documentation live on the
 * interface. It opens no transaction itself: writes resolve their references first, then hand the result to
 * {@code PurchaseOrderStore}, whose methods are the transactions.
 */
@Service
public class PurchaseOrderServiceImpl implements PurchaseOrderService {

    private final PurchaseOrderReferences purchaseOrderReferences;
    private final PurchaseOrderStore purchaseOrderStore;

    /**
     * Creates the service.
     *
     * @param purchaseOrderReferences checks suppliers and products with the modules that own them
     * @param purchaseOrderStore      saves and reads the orders
     */
    public PurchaseOrderServiceImpl(
            PurchaseOrderReferences purchaseOrderReferences,
            PurchaseOrderStore purchaseOrderStore
    ) {
        this.purchaseOrderReferences = purchaseOrderReferences;
        this.purchaseOrderStore = purchaseOrderStore;
    }

    @Override
    public StoredPurchaseOrderDetail create(NewPurchaseOrder request) {
        PurchaseOrderDraft draft = purchaseOrderReferences.resolve(request.businessId(), request.supplierId(),
                request.notes(), request.lines());
        return purchaseOrderStore.insert(request, draft);
    }

    @Override
    public StoredPurchaseOrderDetail update(PurchaseOrderEdit edit) {
        PurchaseOrderDraft draft = purchaseOrderReferences.resolve(edit.businessId(), edit.supplierId(),
                edit.notes(), edit.lines());
        return purchaseOrderStore.replace(edit, draft);
    }

    @Override
    public StoredPurchaseOrderDetail get(UUID purchaseOrderId) {
        return purchaseOrderStore.get(purchaseOrderId);
    }

    @Override
    public CursorPage<StoredPurchaseOrder> list(PurchaseOrderListQuery query) {
        return purchaseOrderStore.list(query);
    }

    @Override
    public StoredPurchaseOrderDetail send(PurchaseOrderStatusChange change) {
        return purchaseOrderStore.send(change);
    }

    @Override
    public StoredPurchaseOrderDetail cancel(PurchaseOrderStatusChange change) {
        return purchaseOrderStore.cancel(change);
    }
}
