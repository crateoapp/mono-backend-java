package com.crateo.inventory.core.dto.response.transfer;

import com.crateo.inventory.core.model.transfer.StoredTransferDetail;
import java.util.List;
import org.jspecify.annotations.NonNull;

/**
 * A stock transfer with its lines.
 *
 * @param transfer the transfer
 * @param lines    its lines
 */
public record TransferDetailRes(@NonNull TransferRes transfer, @NonNull List<TransferLineRes> lines) {

    /**
     * Returns the response for {@code stored}, with costs only when {@code showCost}.
     *
     * @param stored   the stored transfer and lines
     * @param showCost whether the user may see costs
     * @return the response
     */
    public static @NonNull TransferDetailRes from(@NonNull StoredTransferDetail stored, boolean showCost) {
        return new TransferDetailRes(TransferRes.from(stored.transfer()), stored.lines().stream()
                .map(line -> TransferLineRes.from(line, showCost))
                .toList());
    }
}
