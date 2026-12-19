package com.crateo.order.core.entity;

import static com.crateo.order.core.OrderTestFixtures.CURRENCY;
import static com.crateo.order.core.OrderTestFixtures.LATER;
import static com.crateo.order.core.OrderTestFixtures.NET_MINOR;
import static com.crateo.order.core.OrderTestFixtures.NOTES;
import static com.crateo.order.core.OrderTestFixtures.NOW;
import static com.crateo.order.core.OrderTestFixtures.PO_NUMBER;
import static com.crateo.order.core.OrderTestFixtures.PRODUCT_NAME;
import static com.crateo.order.core.OrderTestFixtures.QUANTITY;
import static com.crateo.order.core.OrderTestFixtures.SKU;
import static com.crateo.order.core.OrderTestFixtures.SUPPLIER_NAME;
import static com.crateo.order.core.OrderTestFixtures.UNIT_BASE_QTY;
import static com.crateo.order.core.OrderTestFixtures.UNIT_COST_MINOR;
import static com.crateo.order.core.OrderTestFixtures.UNIT_NAME;
import static com.crateo.order.core.OrderTestFixtures.VAT_MINOR;
import static com.crateo.order.core.OrderTestFixtures.assertFailsWith;
import static com.crateo.order.core.OrderTestFixtures.assertValidationFailure;
import static com.crateo.order.core.OrderTestFixtures.draft;
import static com.crateo.order.core.OrderTestFixtures.resolvedLine;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_DRAFT;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_PO_NUMBER;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.money.MoneyConstants.FIELD_CURRENCY;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.order.core.enums.PurchaseOrderStatus;
import com.crateo.order.core.model.PurchaseOrderDraft;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tax.VatClass;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code PurchaseOrder} and its lines: what a new draft holds, how replacing it recomputes the totals,
 * and the status moves send and cancel allow.
 */
class PurchaseOrderTest {

    private static final long TWO_LINE_QUANTITY = 2L;
    private final UUID businessId = Ids.newId();
    private final UUID userId = Ids.newId();
    private final UUID supplierId = Ids.newId();

    /**
     * Verifies a new order is a draft holding its supplier, notes, priced lines and totals, with nothing sent or
     * cancelled yet.
     */
    @Test
    void startsAsAPricedDraft() {
        PurchaseOrder order = new PurchaseOrder(Ids.newId(), NOW, userId, businessId, PO_NUMBER, CURRENCY,
                draft(supplierId));

        assertThat(order.getBusinessId()).isEqualTo(businessId);
        assertThat(order.getPoNumber()).isEqualTo(PO_NUMBER);
        assertThat(order.getCurrency()).isEqualTo(CURRENCY);
        assertThat(order.getSupplierId()).isEqualTo(supplierId);
        assertThat(order.getSupplierName()).isEqualTo(SUPPLIER_NAME);
        assertThat(order.getNotes()).isEqualTo(NOTES);
        assertThat(order.getStatus()).isEqualTo(PurchaseOrderStatus.DRAFT);
        assertThat(order.getSubtotalMinor()).isEqualTo(NET_MINOR);
        assertThat(order.getVatMinor()).isEqualTo(VAT_MINOR);
        assertThat(order.getTotalMinor()).isEqualTo(NET_MINOR + VAT_MINOR);
        assertThat(order.getSentAt()).isNull();
        assertThat(order.getCancelledAt()).isNull();
        assertThat(order.getLines()).hasSize(1);
    }

    /**
     * Verifies a line keeps the names, quantities and amounts it was priced with, numbered from 1.
     */
    @Test
    void linesKeepTheirSnapshot() {
        PurchaseOrderLine line = new PurchaseOrder(Ids.newId(), NOW, userId, businessId, PO_NUMBER, CURRENCY,
                draft(supplierId)).getLines().getFirst();

        assertThat(line.getId()).isNotNull();
        assertThat(line.getLineNo()).isEqualTo(1);
        assertThat(line.getProductId()).isNotNull();
        assertThat(line.getUnitId()).isNotNull();
        assertThat(line.getSku()).isEqualTo(SKU);
        assertThat(line.getProductName()).isEqualTo(PRODUCT_NAME);
        assertThat(line.getUnitName()).isEqualTo(UNIT_NAME);
        assertThat(line.getUnitBaseQty()).isEqualTo(UNIT_BASE_QTY);
        assertThat(line.getQuantity()).isEqualTo(QUANTITY);
        assertThat(line.getBaseQuantity()).isEqualTo(QUANTITY * UNIT_BASE_QTY);
        assertThat(line.getUnitCostMinor()).isEqualTo(UNIT_COST_MINOR);
        assertThat(line.getVatClass()).isEqualTo(VatClass.STANDARD);
        assertThat(line.getNetMinor()).isEqualTo(NET_MINOR);
        assertThat(line.getVatMinor()).isEqualTo(VAT_MINOR);
    }

    /**
     * Verifies a {@code null} or blank argument to the constructor is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsBadConstructorArguments() {
        assertValidationFailure(() -> new PurchaseOrder(Ids.newId(), NOW, userId, businessId, " ", CURRENCY,
                draft(supplierId)), String.format(MSG_BLANK, FIELD_PO_NUMBER));
        assertValidationFailure(() -> new PurchaseOrder(Ids.newId(), NOW, userId, businessId, PO_NUMBER, " ",
                draft(supplierId)), String.format(MSG_BLANK, FIELD_CURRENCY));
        assertValidationFailure(() -> new PurchaseOrder(Ids.newId(), NOW, userId, businessId, PO_NUMBER, CURRENCY,
                null), String.format(MSG_REQUIRED, FIELD_DRAFT));
    }

    /**
     * Verifies replacing a draft swaps the supplier, notes and lines, renumbers the lines from 1, and totals again.
     */
    @Test
    void replacingADraftRecomputesTheTotals() {
        PurchaseOrder order = purchaseOrder();
        UUID newSupplierId = Ids.newId();
        PurchaseOrderDraft replacement = new PurchaseOrderDraft(newSupplierId, "Other Supplier", null,
                List.of(resolvedLine(VatClass.EXEMPT), resolvedLine(VatClass.STANDARD)));

        order.replaceDraft(replacement, userId, LATER);

        assertThat(order.getSupplierId()).isEqualTo(newSupplierId);
        assertThat(order.getSupplierName()).isEqualTo("Other Supplier");
        assertThat(order.getNotes()).isNull();
        assertThat(order.getLines()).extracting(PurchaseOrderLine::getLineNo).containsExactly(1, 2);
        assertThat(order.getSubtotalMinor()).isEqualTo(TWO_LINE_QUANTITY * NET_MINOR);
        assertThat(order.getVatMinor()).isEqualTo(VAT_MINOR);
        assertThat(order.getTotalMinor()).isEqualTo(TWO_LINE_QUANTITY * NET_MINOR + VAT_MINOR);
        assertThat(order.getUpdatedAt()).isEqualTo(LATER);
        assertThat(order.getUpdatedBy()).isEqualTo(userId);
    }

    /**
     * Verifies replacing refuses a {@code null} draft, and an order that is no longer a draft.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void replacingNeedsADraft() {
        PurchaseOrder order = purchaseOrder();
        assertValidationFailure(() -> order.replaceDraft(null, userId, LATER),
                String.format(MSG_REQUIRED, FIELD_DRAFT));

        order.send(userId, LATER);

        assertFailsWith(() -> order.replaceDraft(draft(supplierId), userId, LATER), CommonErrorCode.CONFLICT);
    }

    /**
     * Verifies sending a draft marks it sent at that time by that user.
     */
    @Test
    void sendsADraft() {
        PurchaseOrder order = purchaseOrder();

        order.send(userId, LATER);

        assertThat(order.getStatus()).isEqualTo(PurchaseOrderStatus.SENT);
        assertThat(order.getSentAt()).isEqualTo(LATER);
        assertThat(order.getUpdatedBy()).isEqualTo(userId);
    }

    /**
     * Verifies an order that is not a draft cannot be sent again or after cancelling.
     */
    @Test
    void refusesToSendTwiceOrAfterCancelling() {
        PurchaseOrder sent = purchaseOrder();
        sent.send(userId, LATER);
        PurchaseOrder cancelled = purchaseOrder();
        cancelled.cancel(userId, LATER);

        assertFailsWith(() -> sent.send(userId, LATER), CommonErrorCode.CONFLICT);
        assertFailsWith(() -> cancelled.send(userId, LATER), CommonErrorCode.CONFLICT);
    }

    /**
     * Verifies a draft and a sent order can be cancelled, which records the time.
     */
    @Test
    void cancelsADraftOrASentOrder() {
        PurchaseOrder draftOrder = purchaseOrder();
        PurchaseOrder sentOrder = purchaseOrder();
        sentOrder.send(userId, NOW);

        draftOrder.cancel(userId, LATER);
        sentOrder.cancel(userId, LATER);

        assertThat(draftOrder.getStatus()).isEqualTo(PurchaseOrderStatus.CANCELLED);
        assertThat(draftOrder.getCancelledAt()).isEqualTo(LATER);
        assertThat(sentOrder.getStatus()).isEqualTo(PurchaseOrderStatus.CANCELLED);
        assertThat(sentOrder.getSentAt()).isEqualTo(NOW);
    }

    /**
     * Verifies a cancelled order cannot be cancelled again.
     */
    @Test
    void refusesToCancelTwice() {
        PurchaseOrder order = purchaseOrder();
        order.cancel(userId, LATER);

        assertFailsWith(() -> order.cancel(userId, LATER), CommonErrorCode.CONFLICT);
    }

    /**
     * Builds a draft order of this test's business.
     *
     * @return the order
     */
    private PurchaseOrder purchaseOrder() {
        return new PurchaseOrder(Ids.newId(), NOW, userId, businessId, PO_NUMBER, CURRENCY, draft(supplierId));
    }
}
