package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.StockTestFixtures.LONG_REASON_CHARACTER;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.StockTestFixtures.REASON;
import static com.crateo.inventory.core.StockTestFixtures.UNIT_COST;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_MOVEMENT_TYPE;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_ZERO_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_REASON;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_UNIT_COST;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_REASON_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.enums.MovementType;
import com.crateo.inventory.core.enums.SourceType;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code MovementDraft}: the arguments its constructor refuses.
 */
class MovementDraftTest {

    private static final UUID PRODUCT_ID = Ids.newId();
    private static final UUID UNIT_ID = Ids.newId();
    private static final String TOO_LONG_REASON = LONG_REASON_CHARACTER.repeat(MAX_REASON_LENGTH + 1);

    /**
     * Verifies a draft is accepted with or without a reason and a reversed movement, and with a reason of the
     * longest allowed length.
     */
    @Test
    void acceptsOptionalValuesMissing() {
        MovementDraft plain = new MovementDraft(PRODUCT_ID, MovementType.OPENING, QTY, UNIT_ID, QTY, UNIT_COST, null,
                null);
        MovementDraft full = new MovementDraft(PRODUCT_ID, MovementType.REVERSAL, -QTY, UNIT_ID, -QTY, UNIT_COST,
                LONG_REASON_CHARACTER.repeat(MAX_REASON_LENGTH), Ids.newId());

        assertThat(plain.reason()).isNull();
        assertThat(full.reversesId()).isNotNull();
    }

    /**
     * Verifies the draft built without a source has none, and one built with a source keeps it.
     */
    @Test
    void sourceIsOptional() {
        MovementSource source = new MovementSource(SourceType.TRANSFER, Ids.newId());
        MovementDraft without = new MovementDraft(PRODUCT_ID, MovementType.OPENING, QTY, UNIT_ID, QTY, UNIT_COST, null,
                null);
        MovementDraft with = new MovementDraft(PRODUCT_ID, MovementType.TRANSFER_IN, QTY, UNIT_ID, QTY, UNIT_COST,
                null, null, source);

        assertThat(without.source()).isNull();
        assertThat(with.source()).isEqualTo(source);
    }

    /**
     * Verifies a {@code null} product, type, unit or cost, a zero quantity, or a too long reason is rejected naming
     * it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(
                () -> new MovementDraft(null, MovementType.ADJUSTMENT, QTY, UNIT_ID, QTY, UNIT_COST, REASON, null),
                String.format(MSG_REQUIRED, FIELD_PRODUCT_ID));
        assertValidationFailure(
                () -> new MovementDraft(PRODUCT_ID, null, QTY, UNIT_ID, QTY, UNIT_COST, REASON, null),
                String.format(MSG_REQUIRED, FIELD_MOVEMENT_TYPE));
        assertValidationFailure(
                () -> new MovementDraft(PRODUCT_ID, MovementType.ADJUSTMENT, QTY, null, QTY, UNIT_COST, REASON, null),
                String.format(MSG_REQUIRED, FIELD_UNIT_ID));
        assertValidationFailure(
                () -> new MovementDraft(PRODUCT_ID, MovementType.ADJUSTMENT, QTY, UNIT_ID, QTY, null, REASON, null),
                String.format(MSG_REQUIRED, FIELD_UNIT_COST));
        assertValidationFailure(
                () -> new MovementDraft(PRODUCT_ID, MovementType.ADJUSTMENT, 0, UNIT_ID, QTY, UNIT_COST, REASON, null),
                DETAIL_ZERO_QTY);
        assertValidationFailure(
                () -> new MovementDraft(PRODUCT_ID, MovementType.ADJUSTMENT, QTY, UNIT_ID, QTY, UNIT_COST,
                        TOO_LONG_REASON, null),
                String.format(MSG_MAX_LENGTH, FIELD_REASON, MAX_REASON_LENGTH, TOO_LONG_REASON.length()));
    }
}
