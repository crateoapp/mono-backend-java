package com.crateo.order.core.model;

import static com.crateo.order.core.OrderTestFixtures.LATER;
import static com.crateo.order.core.OrderTestFixtures.NOW;
import static com.crateo.order.core.OrderTestFixtures.assertValidationFailure;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.order.core.enums.PurchaseOrderStatus;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPageRequest;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code PurchaseOrderListQuery}: what it keeps, that every filter may be {@code null}, and that the
 * page request is required.
 */
class PurchaseOrderListQueryTest {

    /**
     * Verifies the record keeps its filters and page request.
     */
    @Test
    void keepsItsValues() {
        UUID supplierId = Ids.newId();
        CursorPageRequest page = CursorPageRequest.first();

        PurchaseOrderListQuery query = new PurchaseOrderListQuery(PurchaseOrderStatus.SENT, supplierId, NOW, LATER,
                page);

        assertThat(query.status()).isEqualTo(PurchaseOrderStatus.SENT);
        assertThat(query.supplierId()).isEqualTo(supplierId);
        assertThat(query.createdFrom()).isEqualTo(NOW);
        assertThat(query.createdBefore()).isEqualTo(LATER);
        assertThat(query.pageRequest()).isEqualTo(page);
    }

    /**
     * Verifies every filter may be {@code null}.
     */
    @Test
    void allowsNoFilters() {
        PurchaseOrderListQuery query = new PurchaseOrderListQuery(null, null, null, null, CursorPageRequest.first());

        assertThat(query.status()).isNull();
        assertThat(query.supplierId()).isNull();
        assertThat(query.createdFrom()).isNull();
        assertThat(query.createdBefore()).isNull();
    }

    /**
     * Verifies a {@code null} page request is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsANullPageRequest() {
        assertValidationFailure(() -> new PurchaseOrderListQuery(null, null, null, null, null),
                String.format(MSG_REQUIRED, FIELD_PAGE_REQUEST));
    }
}
