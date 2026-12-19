package com.crateo.order.api.event;

import static com.crateo.order.api.OrderApiConstants.AGGREGATE_PURCHASE_ORDER;
import static com.crateo.order.api.OrderApiConstants.EVENT_PURCHASE_ORDER_SENT;
import static com.crateo.order.api.OrderApiConstants.FIELD_PO_NUMBER;
import static com.crateo.order.api.OrderApiConstants.FIELD_PURCHASE_ORDER_ID;
import static com.crateo.order.api.OrderApiConstants.FIELD_SUPPLIER_ID;
import static com.crateo.order.api.OrderApiConstants.FIELD_TOTAL;
import static com.crateo.order.api.OrderApiConstants.PURCHASE_ORDER_SENT_VERSION;
import static com.crateo.order.api.OrderApiConstants.TOPIC_PURCHASE_ORDER_SENT;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.event.DomainEvent;
import com.crateo.platform.contracts.money.Money;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * A purchase order was sent to its supplier.
 *
 * @param purchaseOrderId the purchase order, also the aggregate ID and Kafka key
 * @param poNumber        its number, e.g. {@code PO-000001}
 * @param supplierId      the supplier it names
 * @param total           the order's total including VAT
 */
public record PurchaseOrderSent(
        @NotNull UUID purchaseOrderId,
        @NotBlank String poNumber,
        @NotNull UUID supplierId,
        @NotNull @Valid Money total
) implements DomainEvent {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a component is null or {@code poNumber} is
     *                         blank
     */
    public PurchaseOrderSent {
        Guards.requireNonNull(purchaseOrderId, FIELD_PURCHASE_ORDER_ID);
        Guards.requireNotBlank(poNumber, FIELD_PO_NUMBER);
        Guards.requireNonNull(supplierId, FIELD_SUPPLIER_ID);
        Guards.requireNonNull(total, FIELD_TOTAL);
    }

    @Override
    public @NonNull String eventType() {
        return EVENT_PURCHASE_ORDER_SENT;
    }

    @Override
    public int eventVersion() {
        return PURCHASE_ORDER_SENT_VERSION;
    }

    @Override
    public @NonNull String aggregateType() {
        return AGGREGATE_PURCHASE_ORDER;
    }

    @Override
    public @NonNull String aggregateId() {
        return purchaseOrderId.toString();
    }

    @Override
    public @NonNull String topic() {
        return TOPIC_PURCHASE_ORDER_SENT;
    }
}
