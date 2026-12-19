package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_SOURCE_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_SOURCE_TYPE;

import com.crateo.inventory.core.enums.SourceType;
import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * The document a movement came from, e.g. the transfer that sent the stock.
 *
 * @param type the kind of document
 * @param id   the document
 */
public record MovementSource(@NotNull SourceType type, @NotNull UUID id) {

    /**
     * Validates the record.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a value
     *                                                             is null
     */
    public MovementSource {
        Guards.requireNonNull(type, FIELD_SOURCE_TYPE);
        Guards.requireNonNull(id, FIELD_SOURCE_ID);
    }
}
