package com.crateo.inventory.core.model.transfer;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.FIELD_RECEIVED_QTY;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.MIN_RECEIVED_QTY;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ReceivedLine}: the arguments its constructor refuses; nothing arriving is allowed.
 */
class ReceivedLineTest {

    private static final UUID PRODUCT_ID = Ids.newId();

    /**
     * Verifies zero, the most units, and a quantity in between are accepted.
     */
    @Test
    void acceptsTheQuantityLimits() {
        assertThat(new ReceivedLine(PRODUCT_ID, MIN_RECEIVED_QTY).qty()).isEqualTo(MIN_RECEIVED_QTY);
        assertThat(new ReceivedLine(PRODUCT_ID, MAX_QTY).qty()).isEqualTo(MAX_QTY);
    }

    /**
     * Verifies a {@code null} product or a quantity out of range is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new ReceivedLine(null, MIN_RECEIVED_QTY),
                String.format(MSG_REQUIRED, FIELD_PRODUCT_ID));
        assertValidationFailure(() -> new ReceivedLine(PRODUCT_ID, MIN_RECEIVED_QTY - 1),
                String.format(MSG_BETWEEN, FIELD_RECEIVED_QTY, MIN_RECEIVED_QTY, MAX_QTY, MIN_RECEIVED_QTY - 1));
        assertValidationFailure(() -> new ReceivedLine(PRODUCT_ID, MAX_QTY + 1),
                String.format(MSG_BETWEEN, FIELD_RECEIVED_QTY, MIN_RECEIVED_QTY, MAX_QTY, MAX_QTY + 1));
    }
}
