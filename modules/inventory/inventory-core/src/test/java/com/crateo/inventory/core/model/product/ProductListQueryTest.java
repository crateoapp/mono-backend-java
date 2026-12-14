package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.InventoryTestFixtures.BARCODE;
import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPageRequest;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ProductListQuery}: the filters are optional, the page request is required, and
 * {@code normalized} cleans the SKU and barcode as they are stored.
 */
class ProductListQueryTest {

    private static final String UNNORMALIZED_SKU = "  COKE \t 35CL ";
    private static final String NORMALIZED_SKU = "COKE 35CL";
    private static final String SPACED_BARCODE = " 5449 0000 00996 ";

    /**
     * Verifies a query without filters is accepted and stays without filters when normalized.
     */
    @Test
    void filtersAreOptional() {
        ProductListQuery query = new ProductListQuery(null, null, null, null, CursorPageRequest.first());

        assertThat(query.normalized()).isEqualTo(query);
    }

    /**
     * Verifies {@code normalized} collapses the SKU's spaces, removes the barcode's, and keeps the other filters and
     * the page.
     */
    @Test
    void normalizedCleansTheFilters() {
        UUID categoryId = Ids.newId();
        CursorPageRequest pageRequest = CursorPageRequest.first();
        ProductListQuery query = new ProductListQuery(true, categoryId, UNNORMALIZED_SKU, SPACED_BARCODE, pageRequest);

        assertThat(query.normalized())
                .isEqualTo(new ProductListQuery(true, categoryId, NORMALIZED_SKU, BARCODE, pageRequest));
    }

    /**
     * Verifies {@code normalized} turns a blank SKU or barcode into no filter.
     */
    @Test
    void normalizedDropsBlankFilters() {
        ProductListQuery query = new ProductListQuery(null, null, BLANK, BLANK, CursorPageRequest.first());

        ProductListQuery normalized = query.normalized();

        assertThat(normalized.sku()).isNull();
        assertThat(normalized.barcode()).isNull();
    }

    /**
     * Verifies a {@code null} page request is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullPageRequest() {
        assertValidationFailure(() -> new ProductListQuery(null, null, null, null, null),
                String.format(MSG_REQUIRED, FIELD_PAGE_REQUEST));
    }
}
