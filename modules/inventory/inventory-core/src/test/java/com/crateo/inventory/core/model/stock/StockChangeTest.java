package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.StockTestFixtures.LONG_REASON_CHARACTER;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.StockTestFixtures.REASON;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_ZERO_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_REASON;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_REASON_LENGTH;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StockChange}: the arguments its constructor refuses and the signed quantities it accepts.
 */
class StockChangeTest {

    private static final UUID LOCATION_ID = Ids.newId();
    private static final UUID USER_ID = Ids.newId();
    private static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());
    private static final UUID PRODUCT_ID = Ids.newId();
    private static final UUID UNIT_ID = Ids.newId();
    private static final String TOO_LONG_REASON = LONG_REASON_CHARACTER.repeat(MAX_REASON_LENGTH + 1);

    /**
     * Verifies a positive and a negative quantity, up to the largest allowed, and the longest reason are accepted.
     */
    @Test
    void acceptsSignedQuantities() {
        assertThat(change(QTY, REASON).qty()).isEqualTo(QTY);
        assertThat(change(-MAX_QTY, REASON).qty()).isEqualTo(-MAX_QTY);
        assertThat(change(MAX_QTY, LONG_REASON_CHARACTER.repeat(MAX_REASON_LENGTH)).qty()).isEqualTo(MAX_QTY);
    }

    /**
     * Verifies a {@code null} ID or key, a quantity of zero or beyond the limit, or a blank or too long reason is
     * rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new StockChange(null, USER_ID, KEY, PRODUCT_ID, UNIT_ID, QTY, REASON),
                String.format(MSG_REQUIRED, FIELD_LOCATION_ID));
        assertValidationFailure(() -> new StockChange(LOCATION_ID, null, KEY, PRODUCT_ID, UNIT_ID, QTY, REASON),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new StockChange(LOCATION_ID, USER_ID, null, PRODUCT_ID, UNIT_ID, QTY, REASON),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
        assertValidationFailure(() -> new StockChange(LOCATION_ID, USER_ID, KEY, null, UNIT_ID, QTY, REASON),
                String.format(MSG_REQUIRED, FIELD_PRODUCT_ID));
        assertValidationFailure(() -> new StockChange(LOCATION_ID, USER_ID, KEY, PRODUCT_ID, null, QTY, REASON),
                String.format(MSG_REQUIRED, FIELD_UNIT_ID));
        assertValidationFailure(() -> change(0, REASON), DETAIL_ZERO_QTY);
        assertValidationFailure(() -> change(MAX_QTY + 1, REASON),
                String.format(MSG_BETWEEN, FIELD_QTY, -MAX_QTY, MAX_QTY, MAX_QTY + 1));
        assertValidationFailure(() -> change(QTY, BLANK), String.format(MSG_BLANK, FIELD_REASON));
        assertValidationFailure(() -> change(QTY, TOO_LONG_REASON),
                String.format(MSG_MAX_LENGTH, FIELD_REASON, MAX_REASON_LENGTH, TOO_LONG_REASON.length()));
    }

    /**
     * Builds a change of {@code qty} with {@code reason}.
     *
     * @param qty    the signed quantity
     * @param reason why
     * @return the change
     */
    private static StockChange change(long qty, String reason) {
        return new StockChange(LOCATION_ID, USER_ID, KEY, PRODUCT_ID, UNIT_ID, qty, reason);
    }
}
