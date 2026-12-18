package com.crateo.inventory.core.model.transfer;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_FROM_LOCATION_ID;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_TO_LOCATION_ID;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.StockTestFixtures.LONG_REASON_CHARACTER;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.TransferTestFixtures.NOTE;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_PRODUCT_REPEATED;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_LINES;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.DETAIL_SAME_LOCATION;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.FIELD_NOTE;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.MAX_NOTE_LENGTH;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.MAX_TRANSFER_LINES;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code SendTransferCommand}: the arguments its constructor refuses and the limits it accepts.
 */
class SendTransferCommandTest {

    private static final UUID FROM_ID = Ids.newId();
    private static final UUID TO_ID = Ids.newId();
    private static final UUID USER_ID = Ids.newId();
    private static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());
    private static final int NO_LINES = 0;

    /**
     * Verifies a command is accepted with no note, with a note of the longest allowed length, and with one line and
     * the most lines.
     */
    @Test
    void acceptsTheLimits() {
        String longestNote = LONG_REASON_CHARACTER.repeat(MAX_NOTE_LENGTH);

        assertThat(new SendTransferCommand(FROM_ID, TO_ID, USER_ID, KEY, null, lines(1)).note()).isNull();
        assertThat(new SendTransferCommand(FROM_ID, TO_ID, USER_ID, KEY, longestNote, lines(1)).note())
                .isEqualTo(longestNote);
        assertThat(new SendTransferCommand(FROM_ID, TO_ID, USER_ID, KEY, NOTE, lines(MAX_TRANSFER_LINES)).lines())
                .hasSize(MAX_TRANSFER_LINES);
    }

    /**
     * Verifies a {@code null} location, user, key or lines is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsMissingValues() {
        assertValidationFailure(() -> new SendTransferCommand(null, TO_ID, USER_ID, KEY, NOTE, lines(1)),
                String.format(MSG_REQUIRED, FIELD_FROM_LOCATION_ID));
        assertValidationFailure(() -> new SendTransferCommand(FROM_ID, null, USER_ID, KEY, NOTE, lines(1)),
                String.format(MSG_REQUIRED, FIELD_TO_LOCATION_ID));
        assertValidationFailure(() -> new SendTransferCommand(FROM_ID, TO_ID, null, KEY, NOTE, lines(1)),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new SendTransferCommand(FROM_ID, TO_ID, USER_ID, null, NOTE, lines(1)),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
        assertValidationFailure(() -> new SendTransferCommand(FROM_ID, TO_ID, USER_ID, KEY, NOTE, null),
                String.format(MSG_REQUIRED, FIELD_LINES));
    }

    /**
     * Verifies a transfer from a location to itself, a too long note, no line, too many lines and a repeated product
     * are rejected.
     */
    @Test
    void rejectsInvalidValues() {
        String tooLongNote = LONG_REASON_CHARACTER.repeat(MAX_NOTE_LENGTH + 1);
        TransferLineCommand line = new TransferLineCommand(Ids.newId(), Ids.newId(), QTY);
        List<TransferLineCommand> repeated = List.of(line, line);

        assertValidationFailure(() -> new SendTransferCommand(FROM_ID, FROM_ID, USER_ID, KEY, NOTE, lines(1)),
                String.format(DETAIL_SAME_LOCATION, FROM_ID));
        assertValidationFailure(() -> new SendTransferCommand(FROM_ID, TO_ID, USER_ID, KEY, tooLongNote, lines(1)),
                String.format(MSG_MAX_LENGTH, FIELD_NOTE, MAX_NOTE_LENGTH, tooLongNote.length()));
        assertValidationFailure(() -> new SendTransferCommand(FROM_ID, TO_ID, USER_ID, KEY, NOTE, List.of()),
                String.format(MSG_BETWEEN, FIELD_LINES, 1, MAX_TRANSFER_LINES, NO_LINES));
        assertValidationFailure(
                () -> new SendTransferCommand(FROM_ID, TO_ID, USER_ID, KEY, NOTE, lines(MAX_TRANSFER_LINES + 1)),
                String.format(MSG_BETWEEN, FIELD_LINES, 1, MAX_TRANSFER_LINES, MAX_TRANSFER_LINES + 1));
        assertValidationFailure(() -> new SendTransferCommand(FROM_ID, TO_ID, USER_ID, KEY, NOTE, repeated),
                String.format(DETAIL_PRODUCT_REPEATED, repeated.getFirst().productId()));
    }

    /**
     * Builds {@code count} valid lines of different products.
     *
     * @param count how many
     * @return the lines
     */
    private static List<TransferLineCommand> lines(int count) {
        return IntStream.range(0, count)
                .mapToObj(index -> new TransferLineCommand(Ids.newId(), Ids.newId(), QTY))
                .toList();
    }
}
