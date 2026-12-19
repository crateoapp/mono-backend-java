package com.crateo.customer.core.model;

import static com.crateo.customer.core.CustomerTestFixtures.assertValidationFailure;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NAME;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.page.CursorPageRequest;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code SupplierListQuery}: what it keeps and the argument it refuses.
 */
class SupplierListQueryTest {

    /**
     * Verifies the query keeps its filters and page, and accepts no filters at all.
     */
    @Test
    void keepsItsValues() {
        CursorPageRequest pageRequest = CursorPageRequest.first();

        SupplierListQuery filtered = new SupplierListQuery(true, SUPPLIER_NAME, pageRequest);
        SupplierListQuery unfiltered = new SupplierListQuery(null, null, pageRequest);

        assertThat(filtered.active()).isTrue();
        assertThat(filtered.namePrefix()).isEqualTo(SUPPLIER_NAME);
        assertThat(filtered.pageRequest()).isEqualTo(pageRequest);
        assertThat(unfiltered.active()).isNull();
        assertThat(unfiltered.namePrefix()).isNull();
    }

    /**
     * Verifies a {@code null} page request is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullPageRequest() {
        assertValidationFailure(() -> new SupplierListQuery(null, null, null),
                String.format(MSG_REQUIRED, FIELD_PAGE_REQUEST));
    }
}
