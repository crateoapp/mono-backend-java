package com.crateo.customer.core.model;

import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.page.CursorPageRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * A request for one page of the current business's suppliers.
 *
 * @param active      only active ({@code true}) or inactive ({@code false}) suppliers, or {@code null} for both
 * @param namePrefix  the text a name must start with, ignoring case and accents, or {@code null} for every name
 * @param pageRequest the page asked for
 */
public record SupplierListQuery(
        @Nullable Boolean active,
        @Nullable String namePrefix,
        @NotNull @Valid CursorPageRequest pageRequest
) {

    /**
     * Checks the required part, since Bean Validation doesn't run when a record is built.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code pageRequest} is null
     */
    public SupplierListQuery {
        Guards.requireNonNull(pageRequest, FIELD_PAGE_REQUEST);
    }
}
