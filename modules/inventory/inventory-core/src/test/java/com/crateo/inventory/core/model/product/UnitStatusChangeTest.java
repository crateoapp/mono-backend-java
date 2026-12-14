package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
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
 * Unit tests for {@code UnitStatusChange}: a valid change is kept and invalid arguments are refused.
 */
class UnitStatusChangeTest {

    private static final UUID PRODUCT_ID = Ids.newId();
    private static final UUID UNIT_ID = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final long BELOW_MIN_VERSION = MIN_AGGREGATE_VERSION - 1;

    /**
     * Verifies a change keeps the state asked for.
     */
    @Test
    void keepsTheState() {
        UnitStatusChange change = new UnitStatusChange(PRODUCT_ID, UNIT_ID, VERSION, UPDATED_BY, false);

        assertThat(change.active()).isFalse();
    }

    /**
     * Verifies a {@code null} product, unit or user, or a negative version, is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new UnitStatusChange(null, UNIT_ID, VERSION, UPDATED_BY, false),
                String.format(MSG_REQUIRED, FIELD_PRODUCT_ID));
        assertValidationFailure(() -> new UnitStatusChange(PRODUCT_ID, null, VERSION, UPDATED_BY, false),
                String.format(MSG_REQUIRED, FIELD_UNIT_ID));
        assertValidationFailure(() -> new UnitStatusChange(PRODUCT_ID, UNIT_ID, BELOW_MIN_VERSION, UPDATED_BY,
                false), String.format(MSG_AT_LEAST, FIELD_VERSION, MIN_AGGREGATE_VERSION, BELOW_MIN_VERSION));
        assertValidationFailure(() -> new UnitStatusChange(PRODUCT_ID, UNIT_ID, VERSION, null, false),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
    }
}
