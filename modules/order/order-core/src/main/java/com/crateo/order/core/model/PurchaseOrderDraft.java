package com.crateo.order.core.model;

import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_LINES;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_SUPPLIER_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_SUPPLIER_NAME;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_LINES;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_NOTES_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_SUPPLIER_NAME_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_LINES;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * What a purchase order holds once its supplier and products have been looked up: the content a draft is created with
 * or replaced by.
 *
 * @param supplierId   the supplier
 * @param supplierName the supplier's name now
 * @param notes        free text for the supplier, or {@code null}
 * @param lines        the lines in order, at least one; kept as an unmodifiable copy
 */
public record PurchaseOrderDraft(
        @NotNull UUID supplierId,
        @NotBlank @Size(max = MAX_SUPPLIER_NAME_LENGTH) String supplierName,
        @Nullable @Size(max = MAX_NOTES_LENGTH) String notes,
        @NotEmpty @Size(max = MAX_LINES) List<@NotNull @Valid ResolvedLine> lines
) {

    /**
     * Validates the record, then keeps an unmodifiable copy of {@code lines}.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code supplierId} or {@code lines} is null,
     *                         {@code supplierName} is blank or too long, or {@code lines} is empty or too long
     */
    public PurchaseOrderDraft {
        Guards.requireNonNull(supplierId, FIELD_SUPPLIER_ID);
        Guards.requireNotBlank(supplierName, FIELD_SUPPLIER_NAME);
        Guards.requireMaxLength(supplierName, MAX_SUPPLIER_NAME_LENGTH, FIELD_SUPPLIER_NAME);
        Guards.requireNonNull(lines, FIELD_LINES);
        Guards.requireBetween(lines.size(), MIN_LINES, MAX_LINES, FIELD_LINES);
        lines = List.copyOf(lines);
    }
}
