package com.crateo.inventory.core.model.location;

import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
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
 * Unit tests for {@code LocationStatusChange}: the arguments its constructor refuses.
 */
class LocationStatusChangeTest {

    private static final UUID LOCATION_ID = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final long BELOW_MIN_VERSION = MIN_AGGREGATE_VERSION - 1;

    /**
     * Verifies a change at the first version is accepted.
     */
    @Test
    void acceptsTheFirstVersion() {
        LocationStatusChange change = new LocationStatusChange(LOCATION_ID, MIN_AGGREGATE_VERSION, UPDATED_BY, false);

        assertThat(change.version()).isEqualTo(MIN_AGGREGATE_VERSION);
    }

    /**
     * Verifies a {@code null} location or user, or a negative version, is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new LocationStatusChange(null, VERSION, UPDATED_BY, false),
                String.format(MSG_REQUIRED, FIELD_LOCATION_ID));
        assertValidationFailure(() -> new LocationStatusChange(LOCATION_ID, BELOW_MIN_VERSION, UPDATED_BY, false),
                String.format(MSG_AT_LEAST, FIELD_VERSION, MIN_AGGREGATE_VERSION, BELOW_MIN_VERSION));
        assertValidationFailure(() -> new LocationStatusChange(LOCATION_ID, VERSION, null, false),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
    }
}
