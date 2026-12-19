package com.crateo.order.core.model;

import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_LINES;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_SUPPLIER_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_LINES;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_NOTES_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_LINES;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A purchase order a user starts as a draft. A repeat with the same {@code idempotencyKey} and an equal order returns
 * the first result.
 *
 * @param businessId     the business, from the caller's token
 * @param createdBy      the user writing it
 * @param idempotencyKey the request's key
 * @param supplierId     the supplier it is addressed to
 * @param notes          free text for the supplier, or {@code null}
 * @param lines          what is ordered, at least one and at most {@code MAX_LINES}; kept as an unmodifiable copy
 */
public record NewPurchaseOrder(
        @NotNull UUID businessId,
        @NotNull UUID createdBy,
        @NotNull IdempotencyKey idempotencyKey,
        @NotNull UUID supplierId,
        @Nullable @Size(max = MAX_NOTES_LENGTH) String notes,
        @NotEmpty @Size(max = MAX_LINES) List<@NotNull @Valid PurchaseOrderLineInput> lines
) {

    /**
     * Validates the record, then keeps an unmodifiable copy of {@code lines}.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a required component is null,
     *                         {@code notes} is too long, or {@code lines} is empty or too long
     */
    public NewPurchaseOrder {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(createdBy, FIELD_CREATED_BY);
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(supplierId, FIELD_SUPPLIER_ID);
        Guards.requireNonNull(lines, FIELD_LINES);
        Guards.requireBetween(lines.size(), MIN_LINES, MAX_LINES, FIELD_LINES);
        lines = List.copyOf(lines);
    }
}
