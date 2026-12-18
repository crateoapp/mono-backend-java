package com.crateo.inventory.core.dto.request.transfer;

import static com.crateo.inventory.core.constant.transfer.TransferConstants.MAX_NOTE_LENGTH;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.MAX_TRANSFER_LINES;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code POST /stock/transfers}: stock to send from one location to another, each product once. Needs the
 * {@code Idempotency-Key} header.
 *
 * @param fromLocationId the location the stock leaves
 * @param toLocationId   the location it goes to; not {@code fromLocationId}
 * @param note           a note for the receiver, or {@code null}
 * @param lines          the products to send
 */
public record SendTransferReq(
        @NotNull UUID fromLocationId,
        @NotNull UUID toLocationId,
        @Nullable @Size(max = MAX_NOTE_LENGTH) String note,
        @NotEmpty @Size(max = MAX_TRANSFER_LINES) List<@NotNull @Valid TransferLineReq> lines
) {
}
