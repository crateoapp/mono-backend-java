package com.crateo.order.core.dto.request;

import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_QUANTITY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_UNIT_COST_MINOR;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_QUANTITY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_UNIT_COST_MINOR;

import com.crateo.order.core.model.PurchaseOrderLineInput;
import com.crateo.platform.contracts.tax.VatClass;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * One line of a purchase order request.
 *
 * @param productId     the product
 * @param unitId        the unit of that product the quantity is counted in, e.g. a carton
 * @param quantity      how many of the unit
 * @param unitCostMinor kobo per unit, VAT excluded
 * @param vatClass      how VAT applies; left out, the product's own class is used
 */
public record PurchaseOrderLineReq(
        @NotNull UUID productId,
        @NotNull UUID unitId,
        @NotNull @Min(MIN_QUANTITY) @Max(MAX_QUANTITY) Long quantity,
        @NotNull @Min(MIN_UNIT_COST_MINOR) @Max(MAX_UNIT_COST_MINOR) Long unitCostMinor,
        @Nullable VatClass vatClass
) {

    /**
     * Returns the line as the model the service takes.
     *
     * @return the line input
     */
    public @NonNull PurchaseOrderLineInput toInput() {
        return new PurchaseOrderLineInput(productId, unitId, quantity, unitCostMinor, vatClass);
    }
}
