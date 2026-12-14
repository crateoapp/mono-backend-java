package com.crateo.inventory.core.model.location;

import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.page.CursorPageRequest;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code LocationListQuery}: filters are optional, the page request is not.
 */
class LocationListQueryTest {

    /**
     * Verifies a query without filters is accepted.
     */
    @Test
    void filtersAreOptional() {
        LocationListQuery query = new LocationListQuery(null, null, CursorPageRequest.first());

        assertThat(query.active()).isNull();
        assertThat(query.type()).isNull();
    }

    /**
     * Verifies a {@code null} page request is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullPageRequest() {
        assertValidationFailure(() -> new LocationListQuery(null, null, null),
                String.format(MSG_REQUIRED, FIELD_PAGE_REQUEST));
    }
}
