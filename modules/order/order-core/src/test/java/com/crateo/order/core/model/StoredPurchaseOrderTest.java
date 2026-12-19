package com.crateo.order.core.model;

import static com.crateo.order.core.OrderTestFixtures.CURRENCY;
import static com.crateo.order.core.OrderTestFixtures.LATER;
import static com.crateo.order.core.OrderTestFixtures.NET_MINOR;
import static com.crateo.order.core.OrderTestFixtures.NOTES;
import static com.crateo.order.core.OrderTestFixtures.NOW;
import static com.crateo.order.core.OrderTestFixtures.PO_NUMBER;
import static com.crateo.order.core.OrderTestFixtures.PRODUCT_NAME;
import static com.crateo.order.core.OrderTestFixtures.SKU;
import static com.crateo.order.core.OrderTestFixtures.SUPPLIER_NAME;
import static com.crateo.order.core.OrderTestFixtures.UNIT_NAME;
import static com.crateo.order.core.OrderTestFixtures.VAT_MINOR;
import static com.crateo.order.core.OrderTestFixtures.purchaseOrder;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.order.core.entity.PurchaseOrder;
import com.crateo.order.core.enums.PurchaseOrderStatus;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tax.VatClass;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StoredPurchaseOrder}, {@code StoredPurchaseOrderLine} and {@code StoredPurchaseOrderDetail}:
 * each copies every field of the entity it reads.
 */
class StoredPurchaseOrderTest {

    private final UUID businessId = Ids.newId();
    private final UUID userId = Ids.newId();

    /**
     * Verifies a stored order carries every field of a new draft, with nothing sent, cancelled or updated yet.
     */
    @Test
    void readsANewDraft() {
        PurchaseOrder order = purchaseOrder(businessId);

        StoredPurchaseOrder stored = StoredPurchaseOrder.from(order);

        assertThat(stored.id()).isEqualTo(order.getId());
        assertThat(stored.poNumber()).isEqualTo(PO_NUMBER);
        assertThat(stored.supplierId()).isEqualTo(order.getSupplierId());
        assertThat(stored.supplierName()).isEqualTo(SUPPLIER_NAME);
        assertThat(stored.status()).isEqualTo(PurchaseOrderStatus.DRAFT);
        assertThat(stored.currency()).isEqualTo(CURRENCY);
        assertThat(stored.notes()).isEqualTo(NOTES);
        assertThat(stored.subtotalMinor()).isEqualTo(NET_MINOR);
        assertThat(stored.vatMinor()).isEqualTo(VAT_MINOR);
        assertThat(stored.totalMinor()).isEqualTo(NET_MINOR + VAT_MINOR);
        assertThat(stored.sentAt()).isNull();
        assertThat(stored.cancelledAt()).isNull();
        assertThat(stored.version()).isZero();
        assertThat(stored.createdAt()).isEqualTo(NOW);
        assertThat(stored.createdBy()).isEqualTo(order.getCreatedBy());
        assertThat(stored.updatedAt()).isEqualTo(NOW);
        assertThat(stored.updatedBy()).isNull();
    }

    /**
     * Verifies a stored order carries the send time and the last user after a send.
     */
    @Test
    void readsASentOrder() {
        PurchaseOrder order = purchaseOrder(businessId);
        order.send(userId, LATER);

        StoredPurchaseOrder stored = StoredPurchaseOrder.from(order);

        assertThat(stored.status()).isEqualTo(PurchaseOrderStatus.SENT);
        assertThat(stored.sentAt()).isEqualTo(LATER);
        assertThat(stored.updatedAt()).isEqualTo(LATER);
        assertThat(stored.updatedBy()).isEqualTo(userId);
    }

    /**
     * Verifies a stored line carries every field of the entity line.
     */
    @Test
    void readsALine() {
        PurchaseOrder order = purchaseOrder(businessId);

        StoredPurchaseOrderLine stored = StoredPurchaseOrderLine.from(order.getLines().getFirst());

        assertThat(stored.lineNo()).isEqualTo(1);
        assertThat(stored.sku()).isEqualTo(SKU);
        assertThat(stored.productName()).isEqualTo(PRODUCT_NAME);
        assertThat(stored.unitName()).isEqualTo(UNIT_NAME);
        assertThat(stored.vatClass()).isEqualTo(VatClass.STANDARD);
        assertThat(stored.netMinor()).isEqualTo(NET_MINOR);
        assertThat(stored.vatMinor()).isEqualTo(VAT_MINOR);
    }

    /**
     * Verifies the detail holds the order and its lines in line order.
     */
    @Test
    void readsTheDetail() {
        PurchaseOrder order = purchaseOrder(businessId);

        StoredPurchaseOrderDetail detail = StoredPurchaseOrderDetail.from(order);

        assertThat(detail.order()).isEqualTo(StoredPurchaseOrder.from(order));
        assertThat(detail.lines()).containsExactly(StoredPurchaseOrderLine.from(order.getLines().getFirst()));
    }
}
