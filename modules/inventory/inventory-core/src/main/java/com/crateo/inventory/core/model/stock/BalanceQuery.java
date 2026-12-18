package com.crateo.inventory.core.model.stock;

import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.page.CursorPageRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A request for one page of the stock a location holds.
 *
 * @param locationId  the location
 * @param productId   the only product to list, or {@code null} for all
 * @param pageRequest the page asked for
 */
public record BalanceQuery(
        @NotNull UUID locationId,
        @Nullable UUID productId,
        @NotNull @Valid CursorPageRequest pageRequest
) {

    /**
     * Validates the record.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code locationId} or {@code pageRequest} is null
     */
    public BalanceQuery {
        Guards.requireNonNull(locationId, FIELD_LOCATION_ID);
        Guards.requireNonNull(pageRequest, FIELD_PAGE_REQUEST);
    }
}
