package com.crateo.customer.api.dto.result;

import static com.crateo.customer.api.CustomerApiConstants.FIELD_ID;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * A supplier as another module sees it: enough to show on a document and to know whether it may be used.
 *
 * @param id     the supplier
 * @param name   its name
 * @param active whether new documents may name it
 */
public record SupplierSummary(@NotNull UUID id, @NotBlank String name, boolean active) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code id} is null or {@code name} is blank
     */
    public SupplierSummary {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNotBlank(name, FIELD_NAME);
    }
}
