package com.crateo.inventory.core.model.location;

import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.BRANCH_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.location.LocationConstants.FIELD_TYPE;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.enums.LocationType;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code NewLocation}: what it keeps and the arguments its constructor refuses.
 */
class NewLocationTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID CREATED_BY = Ids.newId();

    /**
     * Verifies a valid location keeps its name as given; normalizing it is the service's job.
     */
    @Test
    void keepsTheNameAsGiven() {
        NewLocation newLocation = new NewLocation(BUSINESS_ID, CREATED_BY, BRANCH_NAME, LocationType.BRANCH);

        assertThat(newLocation.name()).isEqualTo(BRANCH_NAME);
    }

    /**
     * Verifies a {@code null} business, creator or type, or a blank name, is rejected naming the field.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new NewLocation(null, CREATED_BY, BRANCH_NAME, LocationType.BRANCH),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new NewLocation(BUSINESS_ID, null, BRANCH_NAME, LocationType.BRANCH),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new NewLocation(BUSINESS_ID, CREATED_BY, BLANK, LocationType.BRANCH),
                String.format(MSG_BLANK, FIELD_NAME));
        assertValidationFailure(() -> new NewLocation(BUSINESS_ID, CREATED_BY, BRANCH_NAME, null),
                String.format(MSG_REQUIRED, FIELD_TYPE));
    }
}
