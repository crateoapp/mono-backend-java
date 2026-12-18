package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPageRequest;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code MovementQuery}: the arguments its constructor refuses.
 */
class MovementQueryTest {

    private static final UUID LOCATION_ID = Ids.newId();
    private static final UUID PRODUCT_ID = Ids.newId();

    /**
     * Verifies a complete query is accepted.
     */
    @Test
    void acceptsACompleteQuery() {
        assertThat(new MovementQuery(LOCATION_ID, PRODUCT_ID, CursorPageRequest.first()).productId())
                .isEqualTo(PRODUCT_ID);
    }

    /**
     * Verifies a missing location, product or page is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsMissingValues() {
        assertValidationFailure(() -> new MovementQuery(null, PRODUCT_ID, CursorPageRequest.first()),
                String.format(MSG_REQUIRED, FIELD_LOCATION_ID));
        assertValidationFailure(() -> new MovementQuery(LOCATION_ID, null, CursorPageRequest.first()),
                String.format(MSG_REQUIRED, FIELD_PRODUCT_ID));
        assertValidationFailure(() -> new MovementQuery(LOCATION_ID, PRODUCT_ID, null),
                String.format(MSG_REQUIRED, FIELD_PAGE_REQUEST));
    }
}
