package com.crateo.order.core.dto.response;

import static com.crateo.order.core.OrderTestFixtures.purchaseOrder;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.order.core.entity.PurchaseOrder;
import com.crateo.order.core.model.StoredPurchaseOrderDetail;
import com.crateo.platform.contracts.id.Ids;
import org.junit.jupiter.api.Test;

/**
 * Tests the purchase order responses: each copies every field of the stored value it is built from.
 */
class PurchaseOrderResTest {

    /**
     * Verifies the detail response holds the order and line responses of the stored detail.
     */
    @Test
    void copiesTheStoredDetail() {
        PurchaseOrder order = purchaseOrder(Ids.newId());
        StoredPurchaseOrderDetail stored = StoredPurchaseOrderDetail.from(order);

        PurchaseOrderDetailRes res = PurchaseOrderDetailRes.from(stored);

        PurchaseOrderRes header = res.order();
        assertThat(header.id()).isEqualTo(order.getId());
        assertThat(header.poNumber()).isEqualTo(order.getPoNumber());
        assertThat(header.supplierId()).isEqualTo(order.getSupplierId());
        assertThat(header.supplierName()).isEqualTo(order.getSupplierName());
        assertThat(header.status()).isEqualTo(order.getStatus());
        assertThat(header.currency()).isEqualTo(order.getCurrency());
        assertThat(header.notes()).isEqualTo(order.getNotes());
        assertThat(header.subtotalMinor()).isEqualTo(order.getSubtotalMinor());
        assertThat(header.vatMinor()).isEqualTo(order.getVatMinor());
        assertThat(header.totalMinor()).isEqualTo(order.getTotalMinor());
        assertThat(header.sentAt()).isNull();
        assertThat(header.cancelledAt()).isNull();
        assertThat(header.version()).isZero();
        assertThat(header.createdAt()).isEqualTo(order.getCreatedAt());
        assertThat(header.createdBy()).isEqualTo(order.getCreatedBy());
        assertThat(header.updatedAt()).isEqualTo(order.getUpdatedAt());
        assertThat(header.updatedBy()).isNull();
        assertThat(res.lines()).hasSize(1);
        PurchaseOrderLineRes line = res.lines().getFirst();
        assertThat(line.id()).isEqualTo(stored.lines().getFirst().id());
        assertThat(line.lineNo()).isEqualTo(1);
        assertThat(line.productId()).isEqualTo(stored.lines().getFirst().productId());
        assertThat(line.unitId()).isEqualTo(stored.lines().getFirst().unitId());
        assertThat(line.sku()).isEqualTo(stored.lines().getFirst().sku());
        assertThat(line.productName()).isEqualTo(stored.lines().getFirst().productName());
        assertThat(line.unitName()).isEqualTo(stored.lines().getFirst().unitName());
        assertThat(line.unitBaseQty()).isEqualTo(stored.lines().getFirst().unitBaseQty());
        assertThat(line.quantity()).isEqualTo(stored.lines().getFirst().quantity());
        assertThat(line.baseQuantity()).isEqualTo(stored.lines().getFirst().baseQuantity());
        assertThat(line.unitCostMinor()).isEqualTo(stored.lines().getFirst().unitCostMinor());
        assertThat(line.vatClass()).isEqualTo(stored.lines().getFirst().vatClass());
        assertThat(line.netMinor()).isEqualTo(stored.lines().getFirst().netMinor());
        assertThat(line.vatMinor()).isEqualTo(stored.lines().getFirst().vatMinor());
    }
}
