package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.StockTestFixtures.draft;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_ONE_REVERSAL_ONLY;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_PRODUCT_REPEATED;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_DRAFTS;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code PostingRequest}: the arguments its constructor refuses, including two drafts for one product
 * and two reversals.
 */
class PostingRequestTest {

    private static final UUID LOCATION_ID = Ids.newId();
    private static final UUID USER_ID = Ids.newId();
    private static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());
    private static final UUID PRODUCT_ID = Ids.newId();
    private static final UUID OTHER_PRODUCT_ID = Ids.newId();
    private static final int NO_DRAFTS = 0;

    /**
     * Verifies drafts for different products are accepted, and so is one reversal among other drafts.
     */
    @Test
    void acceptsDraftsForDifferentProducts() {
        PostingRequest request = new PostingRequest(LOCATION_ID, USER_ID, KEY,
                List.of(draft(PRODUCT_ID, QTY), draft(OTHER_PRODUCT_ID, Ids.newId())));

        assertThat(request.drafts()).hasSize(2);
    }

    /**
     * Verifies a {@code null} location, user, key or drafts, or no draft, is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        List<MovementDraft> drafts = List.of(draft(PRODUCT_ID, QTY));

        assertValidationFailure(() -> new PostingRequest(null, USER_ID, KEY, drafts),
                String.format(MSG_REQUIRED, FIELD_LOCATION_ID));
        assertValidationFailure(() -> new PostingRequest(LOCATION_ID, null, KEY, drafts),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new PostingRequest(LOCATION_ID, USER_ID, null, drafts),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
        assertValidationFailure(() -> new PostingRequest(LOCATION_ID, USER_ID, KEY, null),
                String.format(MSG_REQUIRED, FIELD_DRAFTS));
        assertValidationFailure(() -> new PostingRequest(LOCATION_ID, USER_ID, KEY, List.of()),
                String.format(MSG_AT_LEAST, FIELD_DRAFTS, 1, NO_DRAFTS));
    }

    /**
     * Verifies two drafts for one product are rejected naming the product, so the ledger never meets a product twice.
     */
    @Test
    void rejectsTwoDraftsForOneProduct() {
        List<MovementDraft> drafts = List.of(draft(PRODUCT_ID, QTY), draft(PRODUCT_ID, -QTY));

        assertValidationFailure(() -> new PostingRequest(LOCATION_ID, USER_ID, KEY, drafts),
                String.format(DETAIL_PRODUCT_REPEATED, PRODUCT_ID));
    }

    /**
     * Verifies two drafts that each reverse a movement are rejected, as a clash on the reversal index could not say
     * which one it was.
     */
    @Test
    void rejectsTwoReversals() {
        List<MovementDraft> drafts = List.of(draft(PRODUCT_ID, Ids.newId()), draft(OTHER_PRODUCT_ID, Ids.newId()));

        assertValidationFailure(() -> new PostingRequest(LOCATION_ID, USER_ID, KEY, drafts), DETAIL_ONE_REVERSAL_ONLY);
    }
}
