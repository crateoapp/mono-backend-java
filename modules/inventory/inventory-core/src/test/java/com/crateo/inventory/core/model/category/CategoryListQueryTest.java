package com.crateo.inventory.core.model.category;

import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.page.CursorPageRequest;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code CategoryListQuery}: the filter is optional and the page request is required.
 */
class CategoryListQueryTest {

    /**
     * Verifies a query without a filter is accepted.
     */
    @Test
    void filterIsOptional() {
        CategoryListQuery query = new CategoryListQuery(null, CursorPageRequest.first());

        assertThat(query.active()).isNull();
    }

    /**
     * Verifies a {@code null} page request is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullPageRequest() {
        assertValidationFailure(() -> new CategoryListQuery(null, null),
                String.format(MSG_REQUIRED, FIELD_PAGE_REQUEST));
    }
}
