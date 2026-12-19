package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.StockTestFixtures.ON_HAND;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.StockTestFixtures.REASON;
import static com.crateo.inventory.core.StockTestFixtures.UNIT_COST;
import static com.crateo.inventory.core.StockTestFixtures.draft;
import static com.crateo.inventory.core.StockTestFixtures.postingRequest;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_DRAFT;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_ON_HAND;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_REQUEST;
import static com.crateo.inventory.core.constant.stock.StockConstants.NO_STOCK;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.enums.MovementType;
import com.crateo.inventory.core.enums.SourceType;
import com.crateo.inventory.core.model.stock.MovementDraft;
import com.crateo.inventory.core.model.stock.MovementSource;
import com.crateo.inventory.core.model.stock.PostingRequest;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StockMovement}: it copies the posting's location, user and key and the draft's values, and its
 * constructor refuses missing values and a negative balance.
 */
class StockMovementTest {

    private static final UUID ID = Ids.newId();
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID PRODUCT_ID = Ids.newId();

    /**
     * Verifies every column comes from the request, the draft or the other arguments.
     */
    @Test
    void copiesTheRequestAndTheDraft() {
        PostingRequest request = postingRequest(draft(PRODUCT_ID, -QTY));
        MovementDraft draft = request.drafts().getFirst();

        StockMovement movement = new StockMovement(ID, BUSINESS_ID, request, draft, ON_HAND, NOW);

        assertThat(movement.getId()).isEqualTo(ID);
        assertThat(movement.getLocationId()).isEqualTo(request.locationId());
        assertThat(movement.getProductId()).isEqualTo(PRODUCT_ID);
        assertThat(movement.getQtyBase()).isEqualTo(-QTY);
        assertThat(movement.getEnteredUnitId()).isEqualTo(draft.enteredUnitId());
        assertThat(movement.getEnteredQty()).isEqualTo(-QTY);
        assertThat(movement.getUnitCost()).isEqualTo(UNIT_COST);
        assertThat(movement.getType()).isEqualTo(MovementType.ADJUSTMENT);
        assertThat(movement.getReason()).isEqualTo(REASON);
        assertThat(movement.getReversesId()).isNull();
        assertThat(movement.getSourceType()).isNull();
        assertThat(movement.getSourceId()).isNull();
        assertThat(movement.getBalanceAfter()).isEqualTo(ON_HAND);
        assertThat(movement.getCreatedBy()).isEqualTo(request.userId());
        assertThat(movement.getCreatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies a reversal keeps the ID of the movement it reverses.
     */
    @Test
    void keepsTheReversedMovement() {
        UUID reversedId = Ids.newId();
        PostingRequest request = postingRequest(draft(PRODUCT_ID, reversedId));

        StockMovement movement = new StockMovement(ID, BUSINESS_ID, request, request.drafts().getFirst(), ON_HAND, NOW);

        assertThat(movement.getType()).isEqualTo(MovementType.REVERSAL);
        assertThat(movement.getReversesId()).isEqualTo(reversedId);
    }

    /**
     * Verifies a draft's source document is kept as its type and ID.
     */
    @Test
    void keepsTheSourceDocument() {
        UUID transferId = Ids.newId();
        MovementDraft draft = new MovementDraft(PRODUCT_ID, MovementType.TRANSFER_OUT, -QTY, Ids.newId(), -QTY,
                UNIT_COST, null, null, new MovementSource(SourceType.TRANSFER, transferId));
        PostingRequest request = postingRequest(draft);

        StockMovement movement = new StockMovement(ID, BUSINESS_ID, request, draft, ON_HAND, NOW);

        assertThat(movement.getType()).isEqualTo(MovementType.TRANSFER_OUT);
        assertThat(movement.getSourceType()).isEqualTo(SourceType.TRANSFER);
        assertThat(movement.getSourceId()).isEqualTo(transferId);
    }

    /**
     * Verifies a {@code null} ID, business, request, draft or time, or a negative balance, is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        PostingRequest request = postingRequest(draft(PRODUCT_ID, QTY));
        MovementDraft draft = request.drafts().getFirst();

        assertValidationFailure(() -> new StockMovement(null, BUSINESS_ID, request, draft, ON_HAND, NOW),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new StockMovement(ID, null, request, draft, ON_HAND, NOW),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new StockMovement(ID, BUSINESS_ID, null, draft, ON_HAND, NOW),
                String.format(MSG_REQUIRED, FIELD_REQUEST));
        assertValidationFailure(() -> new StockMovement(ID, BUSINESS_ID, request, null, ON_HAND, NOW),
                String.format(MSG_REQUIRED, FIELD_DRAFT));
        assertValidationFailure(() -> new StockMovement(ID, BUSINESS_ID, request, draft, NO_STOCK - 1, NOW),
                String.format(MSG_AT_LEAST, FIELD_ON_HAND, NO_STOCK, NO_STOCK - 1));
        assertValidationFailure(() -> new StockMovement(ID, BUSINESS_ID, request, draft, ON_HAND, null),
                String.format(MSG_REQUIRED, FIELD_NOW));
    }
}
