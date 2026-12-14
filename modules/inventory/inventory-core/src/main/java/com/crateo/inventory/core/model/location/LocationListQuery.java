package com.crateo.inventory.core.model.location;

import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;

import com.crateo.inventory.core.enums.LocationType;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.page.CursorPageRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * A request for one page of the current business's locations.
 *
 * @param active      only active ({@code true}) or inactive ({@code false}) locations, or {@code null} for both
 * @param type        the only type to list, or {@code null} for both
 * @param pageRequest the page asked for
 */
public record LocationListQuery(
        @Nullable Boolean active,
        @Nullable LocationType type,
        @NotNull @Valid CursorPageRequest pageRequest
) {

    /**
     * Checks the required part, since Bean Validation doesn't run when a record is built.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code pageRequest} is null
     */
    public LocationListQuery {
        Guards.requireNonNull(pageRequest, FIELD_PAGE_REQUEST);
    }
}
