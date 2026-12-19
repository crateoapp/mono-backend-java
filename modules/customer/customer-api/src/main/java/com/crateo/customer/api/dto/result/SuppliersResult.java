package com.crateo.customer.api.dto.result;

import static com.crateo.customer.api.CustomerApiConstants.FIELD_SUPPLIERS;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * The result of {@code CustomerApi.findSuppliers}: the asked-for IDs that are suppliers of the business, active or
 * not. An ID left out is unknown or another business's; the result never says which.
 *
 * @param suppliers the matching suppliers, possibly none; kept as an unmodifiable copy
 */
public record SuppliersResult(@NotNull List<@NotNull @Valid SupplierSummary> suppliers) {

    /**
     * Validates the record, then keeps an unmodifiable copy of {@code suppliers}.
     *
     * @throws CrateoException      with {@code COMMON_VALIDATION_FAILED} when {@code suppliers} is null
     * @throws NullPointerException when {@code suppliers} holds a null supplier
     */
    public SuppliersResult {
        Guards.requireNonNull(suppliers, FIELD_SUPPLIERS);
        suppliers = List.copyOf(suppliers);
    }
}
