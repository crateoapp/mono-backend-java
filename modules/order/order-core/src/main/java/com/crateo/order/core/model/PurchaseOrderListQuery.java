package com.crateo.order.core.model;

import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;

import com.crateo.order.core.enums.PurchaseOrderStatus;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.page.CursorPageRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A request for one page of the current business's purchase orders.
 *
 * @param status        only orders in this status, or {@code null} for every status
 * @param supplierId    only orders to this supplier, or {@code null} for every supplier
 * @param createdFrom   only orders created at or after this time, or {@code null} for no lower limit
 * @param createdBefore only orders created before this time, or {@code null} for no upper limit
 * @param pageRequest   the page asked for
 */
public record PurchaseOrderListQuery(
        @Nullable PurchaseOrderStatus status,
        @Nullable UUID supplierId,
        @Nullable Instant createdFrom,
        @Nullable Instant createdBefore,
        @NotNull @Valid CursorPageRequest pageRequest
) {

    /**
     * Checks the required part, since Bean Validation doesn't run when a record is built.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code pageRequest} is null
     */
    public PurchaseOrderListQuery {
        Guards.requireNonNull(pageRequest, FIELD_PAGE_REQUEST);
    }
}
