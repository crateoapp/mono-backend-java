package com.crateo.inventory.core;

import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_QTY;
import static com.crateo.inventory.core.StockTestFixtures.UNIT_COST;

import com.crateo.inventory.core.entity.StockTransfer;
import com.crateo.inventory.core.model.transfer.NewTransferLine;
import com.crateo.inventory.core.model.transfer.SendTransferCommand;
import com.crateo.inventory.core.model.transfer.TransferLineCommand;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Shared values and builders for the stock transfer tests: a note, quantities, and send commands, lines and transfers
 * built from them.
 */
public final class TransferTestFixtures {

    public static final String NOTE = "Restock Ikeja before the weekend";
    public static final long SENT_PACKS = 4L;
    public static final long SENT_BASE = SENT_PACKS * PACK_QTY;

    /**
     * Not instantiable.
     */
    private TransferTestFixtures() {
    }

    /**
     * Builds a line of {@code SENT_PACKS} packs of {@code productId} in a new unit, {@code SENT_BASE} base units,
     * valued at {@code UNIT_COST}.
     *
     * @param productId the product
     * @return the line
     */
    public static NewTransferLine newLine(UUID productId) {
        return new NewTransferLine(productId, Ids.newId(), SENT_PACKS, SENT_BASE, UNIT_COST);
    }

    /**
     * Builds a send command from {@code fromLocationId} to {@code toLocationId} by a new user under a new key, with
     * {@code NOTE} and one line for each of {@code lines}.
     *
     * @param fromLocationId the source
     * @param toLocationId   the destination
     * @param lines          the lines to send
     * @return the command
     */
    public static SendTransferCommand sendCommand(UUID fromLocationId, UUID toLocationId, NewTransferLine... lines) {
        List<TransferLineCommand> commandLines = Arrays.stream(lines)
                .map(line -> new TransferLineCommand(line.productId(), line.unitId(), line.enteredQty()))
                .toList();
        return new SendTransferCommand(fromLocationId, toLocationId, Ids.newId(),
                IdempotencyKey.of(Ids.newId()), NOTE, commandLines);
    }

    /**
     * Builds a transfer in transit of {@code businessId}, sent at {@code NOW}, with {@code lines}.
     *
     * @param businessId     the business
     * @param fromLocationId the source
     * @param toLocationId   the destination
     * @param lines          the lines
     * @return the transfer
     */
    public static StockTransfer transfer(
            UUID businessId,
            UUID fromLocationId,
            UUID toLocationId,
            NewTransferLine... lines
    ) {
        StockTransfer transfer = new StockTransfer(Ids.newId(), businessId,
                sendCommand(fromLocationId, toLocationId, lines), NOW);
        Arrays.stream(lines).forEach(line -> transfer.addLine(Ids.newId(), line));
        return transfer;
    }
}
