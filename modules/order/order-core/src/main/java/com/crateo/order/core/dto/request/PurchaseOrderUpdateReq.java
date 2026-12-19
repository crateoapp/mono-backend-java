package com.crateo.order.core.dto.request;

import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_LINES;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_NOTES_LENGTH;

import com.crateo.order.core.model.PurchaseOrderLineInput;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code PUT /purchase-orders/{purchaseOrderId}}: replaces a draft's supplier, notes and lines whole, so a
 * line or note left out is removed.
 *
 * @param version    the version the caller last read; a change on top of a newer one is refused
 * @param supplierId the supplier the order is addressed to
 * @param notes      free text for the supplier
 * @param lines      what is ordered; each product appears once per unit
 */
public record PurchaseOrderUpdateReq(
        @NotNull @PositiveOrZero Long version,
        @NotNull UUID supplierId,
        @Nullable @Size(max = MAX_NOTES_LENGTH) String notes,
        @NotEmpty @Size(max = MAX_LINES) List<@NotNull @Valid PurchaseOrderLineReq> lines
) {

    /**
     * Returns the lines as the models the service takes.
     *
     * @return the line inputs, in order
     */
    public @NonNull List<PurchaseOrderLineInput> toInputs() {
        return lines.stream().map(PurchaseOrderLineReq::toInput).toList();
    }
}
