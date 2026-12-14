package com.crateo.inventory.core.model.location;

import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.BRANCH_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.location.LocationConstants.FIELD_TYPE;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.enums.LocationType;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code LocationEdit}: the arguments its constructor refuses.
 */
class LocationEditTest {

    private static final UUID LOCATION_ID = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final long BELOW_MIN_VERSION = MIN_AGGREGATE_VERSION - 1;
    private static final LocationType TYPE = LocationType.BRANCH;

    /**
     * Verifies an edit at the first version is accepted.
     */
    @Test
    void acceptsTheFirstVersion() {
        LocationEdit edit = new LocationEdit(LOCATION_ID, MIN_AGGREGATE_VERSION, UPDATED_BY, BRANCH_NAME, TYPE);

        assertThat(edit.version()).isEqualTo(MIN_AGGREGATE_VERSION);
    }

    /**
     * Verifies a {@code null} location, user or type, a blank name, or a negative version is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new LocationEdit(null, VERSION, UPDATED_BY, BRANCH_NAME, TYPE),
                String.format(MSG_REQUIRED, FIELD_LOCATION_ID));
        assertValidationFailure(() -> new LocationEdit(LOCATION_ID, BELOW_MIN_VERSION, UPDATED_BY, BRANCH_NAME, TYPE),
                String.format(MSG_AT_LEAST, FIELD_VERSION, MIN_AGGREGATE_VERSION, BELOW_MIN_VERSION));
        assertValidationFailure(() -> new LocationEdit(LOCATION_ID, VERSION, null, BRANCH_NAME, TYPE),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> new LocationEdit(LOCATION_ID, VERSION, UPDATED_BY, BLANK, TYPE),
                String.format(MSG_BLANK, FIELD_NAME));
        assertValidationFailure(() -> new LocationEdit(LOCATION_ID, VERSION, UPDATED_BY, BRANCH_NAME, null),
                String.format(MSG_REQUIRED, FIELD_TYPE));
    }
}
