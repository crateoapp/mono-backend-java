package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_UNIT_COST;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MIN_QTY;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code OpeningLine}: the arguments its constructor refuses and the limits it accepts.
 */
class OpeningLineTest {

    private static final UUID PRODUCT_ID = Ids.newId();
    private static final UUID UNIT_ID = Ids.newId();
    private static final long COST = 25_000L;

    /**
     * Verifies the smallest and largest quantity and a free product are accepted.
     */
    @Test
    void acceptsTheLimits() {
        assertThat(new OpeningLine(PRODUCT_ID, UNIT_ID, MIN_QTY, MIN_AMOUNT).qty()).isEqualTo(MIN_QTY);
        assertThat(new OpeningLine(PRODUCT_ID, UNIT_ID, MAX_QTY, COST).qty()).isEqualTo(MAX_QTY);
    }

    /**
     * Verifies a {@code null} product or unit, a quantity outside its range, or a negative cost is rejected naming
     * it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new OpeningLine(null, UNIT_ID, QTY, COST),
                String.format(MSG_REQUIRED, FIELD_PRODUCT_ID));
        assertValidationFailure(() -> new OpeningLine(PRODUCT_ID, null, QTY, COST),
                String.format(MSG_REQUIRED, FIELD_UNIT_ID));
        assertValidationFailure(() -> new OpeningLine(PRODUCT_ID, UNIT_ID, MIN_QTY - 1, COST),
                String.format(MSG_BETWEEN, FIELD_QTY, MIN_QTY, MAX_QTY, MIN_QTY - 1));
        assertValidationFailure(() -> new OpeningLine(PRODUCT_ID, UNIT_ID, MAX_QTY + 1, COST),
                String.format(MSG_BETWEEN, FIELD_QTY, MIN_QTY, MAX_QTY, MAX_QTY + 1));
        assertValidationFailure(() -> new OpeningLine(PRODUCT_ID, UNIT_ID, QTY, MIN_AMOUNT - 1),
                String.format(MSG_AT_LEAST, FIELD_UNIT_COST, MIN_AMOUNT, MIN_AMOUNT - 1));
    }
}
