package com.crateo.inventory.core.model.transfer;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MIN_QTY;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code TransferLineCommand}: the arguments its constructor refuses and the quantity limits it
 * accepts.
 */
class TransferLineCommandTest {

    private static final UUID PRODUCT_ID = Ids.newId();
    private static final UUID UNIT_ID = Ids.newId();

    /**
     * Verifies the fewest and the most units are accepted.
     */
    @Test
    void acceptsTheQuantityLimits() {
        assertThat(new TransferLineCommand(PRODUCT_ID, UNIT_ID, MIN_QTY).qty()).isEqualTo(MIN_QTY);
        assertThat(new TransferLineCommand(PRODUCT_ID, UNIT_ID, MAX_QTY).qty()).isEqualTo(MAX_QTY);
    }

    /**
     * Verifies a {@code null} product or unit, or a quantity out of range, is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new TransferLineCommand(null, UNIT_ID, MIN_QTY),
                String.format(MSG_REQUIRED, FIELD_PRODUCT_ID));
        assertValidationFailure(() -> new TransferLineCommand(PRODUCT_ID, null, MIN_QTY),
                String.format(MSG_REQUIRED, FIELD_UNIT_ID));
        assertValidationFailure(() -> new TransferLineCommand(PRODUCT_ID, UNIT_ID, MIN_QTY - 1),
                String.format(MSG_BETWEEN, FIELD_QTY, MIN_QTY, MAX_QTY, MIN_QTY - 1));
        assertValidationFailure(() -> new TransferLineCommand(PRODUCT_ID, UNIT_ID, MAX_QTY + 1),
                String.format(MSG_BETWEEN, FIELD_QTY, MIN_QTY, MAX_QTY, MAX_QTY + 1));
    }
}
