package com.crateo.inventory.core.model.category;

import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.CATEGORY_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.category.CategoryConstants.FIELD_CATEGORY_ID;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code CategoryEdit}: the first version is accepted and invalid arguments are refused.
 */
class CategoryEditTest {

    private static final UUID CATEGORY_ID = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final long BELOW_MIN_VERSION = MIN_AGGREGATE_VERSION - 1;

    /**
     * Verifies an edit at the first version is accepted.
     */
    @Test
    void acceptsTheFirstVersion() {
        CategoryEdit edit = new CategoryEdit(CATEGORY_ID, MIN_AGGREGATE_VERSION, UPDATED_BY, CATEGORY_NAME);

        assertThat(edit.version()).isEqualTo(MIN_AGGREGATE_VERSION);
    }

    /**
     * Verifies a {@code null} category or user, a blank name, or a negative version is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new CategoryEdit(null, VERSION, UPDATED_BY, CATEGORY_NAME),
                String.format(MSG_REQUIRED, FIELD_CATEGORY_ID));
        assertValidationFailure(() -> new CategoryEdit(CATEGORY_ID, BELOW_MIN_VERSION, UPDATED_BY, CATEGORY_NAME),
                String.format(MSG_AT_LEAST, FIELD_VERSION, MIN_AGGREGATE_VERSION, BELOW_MIN_VERSION));
        assertValidationFailure(() -> new CategoryEdit(CATEGORY_ID, VERSION, null, CATEGORY_NAME),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> new CategoryEdit(CATEGORY_ID, VERSION, UPDATED_BY, BLANK),
                String.format(MSG_BLANK, FIELD_NAME));
    }
}
