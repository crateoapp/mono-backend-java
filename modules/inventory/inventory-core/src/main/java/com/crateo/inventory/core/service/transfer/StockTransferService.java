package com.crateo.inventory.core.service.transfer;

import com.crateo.inventory.core.model.transfer.ReceiveTransferCommand;
import com.crateo.inventory.core.model.transfer.SendTransferCommand;
import com.crateo.inventory.core.model.transfer.StoredTransferDetail;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Moves stock between two locations in two steps: the source sends it, and the stock is in transit until the
 * destination receives it. Each step runs in one {@code @InventoryTransactional} transaction in the current tenant's
 * scope, once per request key: a repeat with the same request returns the first result and posts nothing.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface StockTransferService {

    /**
     * Takes {@code command.lines()} out of {@code command.fromLocationId()} with {@code TRANSFER_OUT} movements,
     * valued at each product's average cost, and records the transfer as in transit.
     *
     * @param command the locations, user, key, note and lines
     * @return the transfer with its lines
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when a location is missing or inactive, a
     *                                      product is missing, or a unit is not an active unit of its product; with
     *                                      {@code COMMON_VALIDATION_FAILED} when a quantity is too large; with
     *                                      {@code COMMON_CONFLICT} when the stock would go below zero; with
     *                                      {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was used for another
     *                                      request
     */
    StoredTransferDetail send(@NotNull @Valid SendTransferCommand command);

    /**
     * Brings the transfer into {@code command.locationId()} with {@code TRANSFER_IN} movements for everything sent.
     * A product listed in {@code command.shortLines()} arrived short: the part that did not arrive is then written
     * off there as a {@code WRITE_OFF} with the reason "Transit loss", and a {@code TransferReceived} event tells the
     * owner.
     *
     * @param command the receiving location, transfer, user, key and short lines
     * @return the transfer with its lines, as received
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the location is not the transfer's
     *                                      destination or is inactive; with {@code COMMON_VALIDATION_FAILED} when a
     *                                      short line is not on the transfer or received more than was sent; with
     *                                      {@code COMMON_CONFLICT} when the transfer was received already; with
     *                                      {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was used for another
     *                                      request
     */
    StoredTransferDetail receive(@NotNull @Valid ReceiveTransferCommand command);
}
