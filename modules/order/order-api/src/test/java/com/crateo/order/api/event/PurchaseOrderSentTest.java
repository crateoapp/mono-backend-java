package com.crateo.order.api.event;

import static com.crateo.order.api.OrderApiConstants.AGGREGATE_PURCHASE_ORDER;
import static com.crateo.order.api.OrderApiConstants.EVENT_PURCHASE_ORDER_SENT;
import static com.crateo.order.api.OrderApiConstants.FIELD_PO_NUMBER;
import static com.crateo.order.api.OrderApiConstants.FIELD_PURCHASE_ORDER_ID;
import static com.crateo.order.api.OrderApiConstants.FIELD_SUPPLIER_ID;
import static com.crateo.order.api.OrderApiConstants.FIELD_TOTAL;
import static com.crateo.order.api.OrderApiConstants.PURCHASE_ORDER_SENT_VERSION;
import static com.crateo.order.api.OrderApiConstants.TOPIC_PURCHASE_ORDER_SENT;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.money.Money;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code PurchaseOrderSent}: its envelope fields and the components it refuses.
 */
class PurchaseOrderSentTest {

    private static final UUID ORDER_ID = Ids.newId();
    private static final UUID SUPPLIER_ID = Ids.newId();
    private static final String PO_NUMBER = "PO-000001";
    private static final Money TOTAL = Money.of(2_150_000L, "NGN");

    /**
     * Verifies the event keeps its components and reports its type, version, aggregate and topic.
     */
    @Test
    void describesItself() {
        PurchaseOrderSent event = new PurchaseOrderSent(ORDER_ID, PO_NUMBER, SUPPLIER_ID, TOTAL);

        assertThat(event.purchaseOrderId()).isEqualTo(ORDER_ID);
        assertThat(event.poNumber()).isEqualTo(PO_NUMBER);
        assertThat(event.supplierId()).isEqualTo(SUPPLIER_ID);
        assertThat(event.total()).isEqualTo(TOTAL);
        assertThat(event.eventType()).isEqualTo(EVENT_PURCHASE_ORDER_SENT);
        assertThat(event.eventVersion()).isEqualTo(PURCHASE_ORDER_SENT_VERSION);
        assertThat(event.aggregateType()).isEqualTo(AGGREGATE_PURCHASE_ORDER);
        assertThat(event.aggregateId()).isEqualTo(ORDER_ID.toString());
        assertThat(event.topic()).isEqualTo(TOPIC_PURCHASE_ORDER_SENT);
    }

    /**
     * Verifies a {@code null} order, supplier or total is rejected with {@code MSG_REQUIRED}, and a blank number with
     * {@code MSG_BLANK}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsBadComponents() {
        assertFails(() -> new PurchaseOrderSent(null, PO_NUMBER, SUPPLIER_ID, TOTAL),
                String.format(MSG_REQUIRED, FIELD_PURCHASE_ORDER_ID));
        assertFails(() -> new PurchaseOrderSent(ORDER_ID, " ", SUPPLIER_ID, TOTAL),
                String.format(MSG_BLANK, FIELD_PO_NUMBER));
        assertFails(() -> new PurchaseOrderSent(ORDER_ID, PO_NUMBER, null, TOTAL),
                String.format(MSG_REQUIRED, FIELD_SUPPLIER_ID));
        assertFails(() -> new PurchaseOrderSent(ORDER_ID, PO_NUMBER, SUPPLIER_ID, null),
                String.format(MSG_REQUIRED, FIELD_TOTAL));
    }

    /**
     * Asserts {@code call} fails validation with {@code detail}.
     *
     * @param call   the call
     * @param detail the expected message
     */
    private static void assertFails(ThrowingCallable call, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
