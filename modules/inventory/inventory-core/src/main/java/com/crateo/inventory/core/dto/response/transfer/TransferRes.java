package com.crateo.inventory.core.dto.response.transfer;

import com.crateo.inventory.core.enums.TransferStatus;
import com.crateo.inventory.core.model.transfer.StoredTransfer;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A stock transfer, without its lines, in the bodies of the {@code /stock} transfer routes; the users are AuthModule
 * user IDs.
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
public record TransferRes(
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
     * Returns the response for {@code stored}.
     *
     * @param stored the stored transfer
     * @return the response
     */
    public static @NonNull TransferRes from(@NonNull StoredTransfer stored) {
        return new TransferRes(stored.id(), stored.fromLocationId(), stored.toLocationId(), stored.status(),
                stored.note(), stored.sentBy(), stored.sentAt(), stored.receivedBy(), stored.receivedAt());
    }
}
