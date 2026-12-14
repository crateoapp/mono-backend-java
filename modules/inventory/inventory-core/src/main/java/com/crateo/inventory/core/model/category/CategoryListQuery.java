package com.crateo.inventory.core.model.category;

import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.page.CursorPageRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * Which of the current tenant's categories to list, and the page.
 *
 * @param active      only active or only inactive categories, or {@code null} for both
 * @param pageRequest the page asked for
 */
public record CategoryListQuery(
        @Nullable Boolean active,
        @NotNull @Valid CursorPageRequest pageRequest
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code pageRequest} is null
     */
    public CategoryListQuery {
        Guards.requireNonNull(pageRequest, FIELD_PAGE_REQUEST);
    }
}
