package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.page.CursorPageRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * A request for one page of the movements of one product at one location.
 *
 * @param locationId  the location
 * @param productId   the product
 * @param pageRequest the page asked for
 */
public record MovementQuery(
        @NotNull UUID locationId,
        @NotNull UUID productId,
        @NotNull @Valid CursorPageRequest pageRequest
) {

    /**
     * Validates the record.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an
     *                                                             argument is null
     */
    public MovementQuery {
        Guards.requireNonNull(locationId, FIELD_LOCATION_ID);
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
        Guards.requireNonNull(pageRequest, FIELD_PAGE_REQUEST);
    }
}
