package com.crateo.inventory.core.model.transfer;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.StockTestFixtures.UNIT_COST;
import static com.crateo.inventory.core.TransferTestFixtures.SENT_BASE;
import static com.crateo.inventory.core.TransferTestFixtures.SENT_PACKS;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_UNIT_COST;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_BASE_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MIN_QTY;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code NewTransferLine}: the arguments its constructor refuses and the quantity limits it accepts.
 */
class NewTransferLineTest {

    private static final UUID PRODUCT_ID = Ids.newId();
    private static final UUID UNIT_ID = Ids.newId();

    /**
     * Verifies the fewest and the most units, entered and in base units, are accepted.
     */
    @Test
    void acceptsTheQuantityLimits() {
        assertThat(new NewTransferLine(PRODUCT_ID, UNIT_ID, MIN_QTY, MIN_QTY, UNIT_COST).qtyBase())
                .isEqualTo(MIN_QTY);
        assertThat(new NewTransferLine(PRODUCT_ID, UNIT_ID, MAX_QTY, MAX_BASE_QTY, UNIT_COST).qtyBase())
                .isEqualTo(MAX_BASE_QTY);
    }

    /**
     * Verifies a {@code null} product, unit or cost, or a quantity out of range, is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new NewTransferLine(null, UNIT_ID, SENT_PACKS, SENT_BASE, UNIT_COST),
                String.format(MSG_REQUIRED, FIELD_PRODUCT_ID));
        assertValidationFailure(() -> new NewTransferLine(PRODUCT_ID, null, SENT_PACKS, SENT_BASE, UNIT_COST),
                String.format(MSG_REQUIRED, FIELD_UNIT_ID));
        assertValidationFailure(() -> new NewTransferLine(PRODUCT_ID, UNIT_ID, MIN_QTY - 1, SENT_BASE, UNIT_COST),
                String.format(MSG_BETWEEN, FIELD_QTY, MIN_QTY, MAX_QTY, MIN_QTY - 1));
        assertValidationFailure(() -> new NewTransferLine(PRODUCT_ID, UNIT_ID, SENT_PACKS, MIN_QTY - 1, UNIT_COST),
                String.format(MSG_BETWEEN, FIELD_QTY, MIN_QTY, MAX_BASE_QTY, MIN_QTY - 1));
        assertValidationFailure(() -> new NewTransferLine(PRODUCT_ID, UNIT_ID, SENT_PACKS, SENT_BASE, null),
                String.format(MSG_REQUIRED, FIELD_UNIT_COST));
    }
}
