package com.crateo.order.core.model;

import static com.crateo.order.core.OrderTestFixtures.assertValidationFailure;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_PURCHASE_ORDER_ID;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code PurchaseOrderStatusChange}: what it keeps and the arguments it refuses.
 */
class PurchaseOrderStatusChangeTest {

    private static final UUID ORDER_ID = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final long BELOW_MIN_VERSION = MIN_AGGREGATE_VERSION - 1;

    /**
     * Verifies the record keeps its values, and accepts the first version.
     */
    @Test
    void keepsItsValues() {
        PurchaseOrderStatusChange change = new PurchaseOrderStatusChange(ORDER_ID, MIN_AGGREGATE_VERSION, UPDATED_BY);

        assertThat(change.purchaseOrderId()).isEqualTo(ORDER_ID);
        assertThat(change.version()).isEqualTo(MIN_AGGREGATE_VERSION);
        assertThat(change.updatedBy()).isEqualTo(UPDATED_BY);
    }

    /**
     * Verifies a {@code null} order or user is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertValidationFailure(() -> new PurchaseOrderStatusChange(null, MIN_AGGREGATE_VERSION, UPDATED_BY),
                String.format(MSG_REQUIRED, FIELD_PURCHASE_ORDER_ID));
        assertValidationFailure(() -> new PurchaseOrderStatusChange(ORDER_ID, MIN_AGGREGATE_VERSION, null),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
    }

    /**
     * Verifies a negative version is rejected with {@code MSG_AT_LEAST}.
     */
    @Test
    void rejectsANegativeVersion() {
        assertValidationFailure(() -> new PurchaseOrderStatusChange(ORDER_ID, BELOW_MIN_VERSION, UPDATED_BY),
                String.format(MSG_AT_LEAST, FIELD_VERSION, MIN_AGGREGATE_VERSION, BELOW_MIN_VERSION));
    }
}
