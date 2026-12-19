package com.crateo.order.core.model;

import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_LINES;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_PURCHASE_ORDER_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_SUPPLIER_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_LINES;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_NOTES_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_LINES;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A replacement of a draft purchase order's supplier, notes and lines.
 *
 * @param businessId      the business, from the caller's token
 * @param purchaseOrderId the draft
 * @param version         the version the caller read
 * @param updatedBy       the user changing it
 * @param supplierId      the supplier it is addressed to
 * @param notes           free text for the supplier, or {@code null}
 * @param lines           what is ordered, at least one and at most {@code MAX_LINES}; kept as an unmodifiable copy
 */
public record PurchaseOrderEdit(
        @NotNull UUID businessId,
        @NotNull UUID purchaseOrderId,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull UUID updatedBy,
        @NotNull UUID supplierId,
        @Nullable @Size(max = MAX_NOTES_LENGTH) String notes,
        @NotEmpty @Size(max = MAX_LINES) List<@NotNull @Valid PurchaseOrderLineInput> lines
) {

    /**
     * Validates the record, then keeps an unmodifiable copy of {@code lines}.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a required component is null,
     *                         {@code version} is negative, or {@code lines} is empty or too long
     */
    public PurchaseOrderEdit {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(purchaseOrderId, FIELD_PURCHASE_ORDER_ID);
        Guards.requireAtLeast(version, MIN_AGGREGATE_VERSION, FIELD_VERSION);
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
        Guards.requireNonNull(supplierId, FIELD_SUPPLIER_ID);
        Guards.requireNonNull(lines, FIELD_LINES);
        Guards.requireBetween(lines.size(), MIN_LINES, MAX_LINES, FIELD_LINES);
        lines = List.copyOf(lines);
    }
}
