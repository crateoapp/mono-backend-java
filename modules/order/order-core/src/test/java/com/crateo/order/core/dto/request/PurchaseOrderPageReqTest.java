package com.crateo.order.core.dto.request;

import static com.crateo.order.core.OrderTestFixtures.LATER;
import static com.crateo.order.core.OrderTestFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.order.core.enums.PurchaseOrderStatus;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Tests {@code PurchaseOrderPageReq}: its filters default to none and are kept as set.
 */
class PurchaseOrderPageReqTest {

    /**
     * Verifies a new request has no filters.
     */
    @Test
    void startsWithoutFilters() {
        PurchaseOrderPageReq query = new PurchaseOrderPageReq();

        assertThat(query.getStatus()).isNull();
        assertThat(query.getSupplierId()).isNull();
        assertThat(query.getCreatedFrom()).isNull();
        assertThat(query.getCreatedBefore()).isNull();
    }

    /**
     * Verifies the filters read back as set.
     */
    @Test
    void keepsTheFilters() {
        UUID supplierId = Ids.newId();
        PurchaseOrderPageReq query = new PurchaseOrderPageReq();

        query.setStatus(PurchaseOrderStatus.CANCELLED);
        query.setSupplierId(supplierId);
        query.setCreatedFrom(NOW);
        query.setCreatedBefore(LATER);

        assertThat(query.getStatus()).isEqualTo(PurchaseOrderStatus.CANCELLED);
        assertThat(query.getSupplierId()).isEqualTo(supplierId);
        assertThat(query.getCreatedFrom()).isEqualTo(NOW);
        assertThat(query.getCreatedBefore()).isEqualTo(LATER);
    }
}
