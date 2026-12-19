package com.crateo.inventory.core.model.transfer;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_FROM_LOCATION_ID;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_TO_LOCATION_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_PRODUCT_REPEATED;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_LINES;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.DETAIL_SAME_LOCATION;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.FIELD_NOTE;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.MAX_NOTE_LENGTH;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.MAX_TRANSFER_LINES;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Stock to send from one location to another.
 *
 * @param fromLocationId the location the stock leaves
 * @param toLocationId   the location it goes to; not {@code fromLocationId}
 * @param userId         the user sending it
 * @param idempotencyKey the request's key
 * @param note           a note for the receiver, or {@code null}
 * @param lines          the products to send, each once
 */
public record SendTransferCommand(
        @NotNull UUID fromLocationId,
        @NotNull UUID toLocationId,
        @NotNull UUID userId,
        @NotNull IdempotencyKey idempotencyKey,
        @Nullable @Size(max = MAX_NOTE_LENGTH) String note,
        @NotEmpty @Size(max = MAX_TRANSFER_LINES) List<@NotNull @Valid TransferLineCommand> lines
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a value is null, the two locations are one,
     *                         {@code note} is too long, {@code lines} has none or too many, or a product is repeated
     */
    public SendTransferCommand {
        Guards.requireNonNull(fromLocationId, FIELD_FROM_LOCATION_ID);
        Guards.requireNonNull(toLocationId, FIELD_TO_LOCATION_ID);
        Guards.requireNonNull(userId, FIELD_CREATED_BY);
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(lines, FIELD_LINES);
        if (fromLocationId.equals(toLocationId)) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED, String.format(DETAIL_SAME_LOCATION,
                    fromLocationId));
        }
        if (Objects.nonNull(note)) {
            Guards.requireMaxLength(note, MAX_NOTE_LENGTH, FIELD_NOTE);
        }
        Guards.requireBetween(lines.size(), 1, MAX_TRANSFER_LINES, FIELD_LINES);
        Guards.requireDistinct(lines, TransferLineCommand::productId, DETAIL_PRODUCT_REPEATED);
    }
}
