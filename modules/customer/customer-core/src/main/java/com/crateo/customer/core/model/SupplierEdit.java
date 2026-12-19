package com.crateo.customer.core.model;

import static com.crateo.customer.core.constant.SupplierConstants.FIELD_DETAILS;
import static com.crateo.customer.core.constant.SupplierConstants.FIELD_SUPPLIER_ID;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * A change of a supplier's details by a user, on top of the version they last read. The details replace the stored
 * ones whole.
 *
 * @param supplierId the supplier
 * @param version    the version the caller last read
 * @param updatedBy  the user making the change
 * @param details    the new details
 */
public record SupplierEdit(
        @NotNull UUID supplierId,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull UUID updatedBy,
        @NotNull @Valid SupplierDetails details
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when any object component is null, or
     *                         {@code version} is negative
     */
    public SupplierEdit {
        Guards.requireNonNull(supplierId, FIELD_SUPPLIER_ID);
        Guards.requireAtLeast(version, MIN_AGGREGATE_VERSION, FIELD_VERSION);
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
        Guards.requireNonNull(details, FIELD_DETAILS);
    }
}
