package com.crateo.inventory.core.model.category;

import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.CATEGORY_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code NewCategory}: what it keeps and the arguments its constructor refuses.
 */
class NewCategoryTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID CREATED_BY = Ids.newId();

    /**
     * Verifies a valid category keeps its name as given; normalizing it is the service's job.
     */
    @Test
    void keepsTheNameAsGiven() {
        NewCategory newCategory = new NewCategory(BUSINESS_ID, CREATED_BY, CATEGORY_NAME);

        assertThat(newCategory.name()).isEqualTo(CATEGORY_NAME);
    }

    /**
     * Verifies a {@code null} business or creator, or a blank name, is rejected naming the field.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new NewCategory(null, CREATED_BY, CATEGORY_NAME),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new NewCategory(BUSINESS_ID, null, CATEGORY_NAME),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new NewCategory(BUSINESS_ID, CREATED_BY, BLANK),
                String.format(MSG_BLANK, FIELD_NAME));
    }
}
