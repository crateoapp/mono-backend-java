package com.crateo.inventory.core.model.transfer;

import com.crateo.inventory.core.entity.StockTransfer;
import com.crateo.inventory.core.entity.StockTransferLine;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.NonNull;

/**
 * A transfer with its lines, as stored. Also the result a send or receipt stores for its idempotency key.
 *
 * @param transfer the transfer
 * @param lines    its lines, in the order of their IDs
 */
public record StoredTransferDetail(@NonNull StoredTransfer transfer, @NonNull List<StoredTransferLine> lines) {

    /**
     * Returns the stored form of {@code transfer} and its lines, sorted by line ID. O(n log n) in the line count.
     *
     * @param transfer the transfer row, with its lines loaded
     * @return the transfer and its lines as plain values
     */
    public static @NonNull StoredTransferDetail from(@NonNull StockTransfer transfer) {
        return new StoredTransferDetail(StoredTransfer.from(transfer), transfer.getLines().stream()
                .sorted(Comparator.comparing(StockTransferLine::getId))
                .map(StoredTransferLine::from)
                .toList());
    }
}
