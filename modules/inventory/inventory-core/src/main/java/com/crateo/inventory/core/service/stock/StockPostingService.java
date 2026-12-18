package com.crateo.inventory.core.service.stock;

import com.crateo.inventory.core.model.stock.OpeningCommand;
import com.crateo.inventory.core.model.stock.PostedMovements;
import com.crateo.inventory.core.model.stock.ReversalCommand;
import com.crateo.inventory.core.model.stock.StockChange;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Changes stock by posting movements to the ledger: the first count, adjustments, write-offs and their reversals.
 * Each runs in one {@code @InventoryTransactional} transaction in the current tenant's scope, once per request key: a
 * repeat with the same request returns the first result and posts nothing. Stock never goes below zero.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface StockPostingService {

    /**
     * Records the first count of {@code command.lines()} at {@code command.locationId()}, which must be each
     * product's first movement there. Each line's quantity is converted to base units, valued at its cost per base
     * unit, and the product's average cost becomes the weighted average of the stock held at every location and this
     * count.
     *
     * @param command the location, user, key and lines
     * @return the {@code OPENING} movements, in the order of the lines
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the location is missing or inactive, a
     *                                      product is missing, or a unit is not an active unit of its product; with
     *                                      {@code COMMON_VALIDATION_FAILED} when a product is on two lines or a
     *                                      quantity is too large; with {@code COMMON_CONFLICT} when a product
     *                                      already has stock history at the location; with
     *                                      {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was used for another
     *                                      request
     */
    PostedMovements openStock(@NotNull @Valid OpeningCommand command);

    /**
     * Adds or removes {@code change.qty()} of one product at a location, valued at the product's average cost, which
     * it leaves unchanged.
     *
     * @param change the location, user, key, product, unit, signed quantity and reason
     * @return the {@code ADJUSTMENT} movement
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the location is missing or inactive, the
     *                                      product is missing, or the unit is not an active unit of the product; with
     *                                      {@code COMMON_VALIDATION_FAILED} when the quantity is too large; with
     *                                      {@code COMMON_CONFLICT} when the stock would go below zero; with
     *                                      {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was used for another
     *                                      request
     */
    PostedMovements adjust(@NotNull @Valid StockChange change);

    /**
     * Removes {@code change.qty()} of one product from a location, e.g. damaged or expired goods, valued at the
     * product's average cost.
     *
     * @param change the location, user, key, product, unit, positive quantity and reason
     * @return the {@code WRITE_OFF} movement
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when the quantity is not positive or
     *                                      too large; otherwise as {@code adjust}
     */
    PostedMovements writeOff(@NotNull @Valid StockChange change);

    /**
     * Undoes one adjustment or write-off with a movement of the opposite quantity, valued as the original, which it
     * points back to. A movement can be reversed once.
     *
     * @param command the location, movement, user, key and reason
     * @return the {@code REVERSAL} movement
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the location has no such movement; with
     *                                      {@code COMMON_CONFLICT} when it is not an adjustment or a write-off, was
     *                                      reversed already, or the reversal would take stock below zero; with
     *                                      {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was used for another
     *                                      request
     */
    PostedMovements reverse(@NotNull @Valid ReversalCommand command);
}
