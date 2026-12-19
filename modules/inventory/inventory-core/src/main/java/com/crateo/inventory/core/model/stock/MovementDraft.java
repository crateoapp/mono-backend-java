package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_MOVEMENT_TYPE;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_ZERO_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_UNIT_COST;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_REASON;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_REASON_LENGTH;

import com.crateo.inventory.core.enums.MovementType;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One movement a service wants {@code StockLedger} to post at a location: what changes, in base units and in the unit
 * it was entered in, and what it is valued at.
 *
 * @param productId     the product
 * @param type          what the movement is
 * @param qtyBase       the signed change, in base units; never zero
 * @param enteredUnitId the unit the quantity was entered in
 * @param enteredQty    the signed quantity in that unit
 * @param unitCost      the value of one base unit, in kobo
 * @param reason        why, or {@code null} when none was given
 * @param reversesId    the movement this one reverses, or {@code null}
 * @param source        the document it came from, or {@code null}
 */
public record MovementDraft(
        @NotNull UUID productId,
        @NotNull MovementType type,
        long qtyBase,
        @NotNull UUID enteredUnitId,
        long enteredQty,
        @NotNull BigDecimal unitCost,
        @Nullable @Size(max = MAX_REASON_LENGTH) String reason,
        @Nullable UUID reversesId,
        @Nullable @Valid MovementSource source
) {

    /**
     * Creates a draft that came from no document.
     *
     * @param productId     the product
     * @param type          what the movement is
     * @param qtyBase       the signed change, in base units
     * @param enteredUnitId the unit the quantity was entered in
     * @param enteredQty    the signed quantity in that unit
     * @param unitCost      the value of one base unit, in kobo
     * @param reason        why, or {@code null} when none was given
     * @param reversesId    the movement this one reverses, or {@code null}
     * @throws CrateoException as the canonical constructor does
     */
    public MovementDraft(
            UUID productId,
            MovementType type,
            long qtyBase,
            UUID enteredUnitId,
            long enteredQty,
            BigDecimal unitCost,
            @Nullable String reason,
            @Nullable UUID reversesId
    ) {
        this(productId, type, qtyBase, enteredUnitId, enteredQty, unitCost, reason, reversesId, null);
    }

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a required value is null,
     *                         {@code qtyBase} is zero, or {@code reason} is too long
     */
    public MovementDraft {
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
        Guards.requireNonNull(type, FIELD_MOVEMENT_TYPE);
        Guards.requireNonNull(enteredUnitId, FIELD_UNIT_ID);
        Guards.requireNonNull(unitCost, FIELD_UNIT_COST);
        if (qtyBase == 0) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED, DETAIL_ZERO_QTY);
        }
        if (Objects.nonNull(reason)) {
            Guards.requireMaxLength(reason, MAX_REASON_LENGTH, FIELD_REASON);
        }
    }
}
