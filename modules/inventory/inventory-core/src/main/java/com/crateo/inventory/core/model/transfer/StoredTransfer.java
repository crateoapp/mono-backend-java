package com.crateo.inventory.core.model.transfer;

import com.crateo.inventory.core.entity.StockTransfer;
import com.crateo.inventory.core.enums.TransferStatus;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A transfer as stored, without its lines. Also part of the result a send or receipt stores for its idempotency key,
 * so it holds plain values only.
 *
 * @param id             the transfer
 * @param fromLocationId the location the stock left
 * @param toLocationId   the location it goes to
 * @param status         where it stands
 * @param note           the note for the receiver, or {@code null}
 * @param sentBy         the user who sent it
 * @param sentAt         when it was sent
 * @param receivedBy     the user who received it, or {@code null} while in transit
 * @param receivedAt     when it was received, or {@code null} while in transit
 */
public record StoredTransfer(
        @NonNull UUID id,
        @NonNull UUID fromLocationId,
        @NonNull UUID toLocationId,
        @NonNull TransferStatus status,
        @Nullable String note,
        @NonNull UUID sentBy,
        @NonNull Instant sentAt,
        @Nullable UUID receivedBy,
        @Nullable Instant receivedAt
) {

    /**
     * Returns the stored form of {@code transfer}.
     *
     * @param transfer the transfer row
     * @return the transfer as plain values
     */
    public static @NonNull StoredTransfer from(@NonNull StockTransfer transfer) {
        return new StoredTransfer(transfer.getId(), transfer.getFromLocationId(), transfer.getToLocationId(),
                transfer.getStatus(), transfer.getNote(), transfer.getSentBy(), transfer.getSentAt(),
                transfer.getReceivedBy(), transfer.getReceivedAt());
    }
}
