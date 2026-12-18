package com.crateo.inventory.core.model.transfer;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_TRANSFER_ID;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_PRODUCT_REPEATED;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_LINES;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.MAX_TRANSFER_LINES;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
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
 * Unit tests for {@code ReceiveTransferCommand}: the arguments its constructor refuses; no short line means
 * everything arrived.
 */
class ReceiveTransferCommandTest {

    private static final UUID LOCATION_ID = Ids.newId();
    private static final UUID TRANSFER_ID = Ids.newId();
    private static final UUID USER_ID = Ids.newId();
    private static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());

    /**
     * Verifies no short line and the most short lines are accepted.
     */
    @Test
    void acceptsTheLineLimits() {
        assertThat(new ReceiveTransferCommand(LOCATION_ID, TRANSFER_ID, USER_ID, KEY, List.of()).shortLines())
                .isEmpty();
        assertThat(new ReceiveTransferCommand(LOCATION_ID, TRANSFER_ID, USER_ID, KEY, lines(MAX_TRANSFER_LINES))
                .shortLines()).hasSize(MAX_TRANSFER_LINES);
    }

    /**
     * Verifies a {@code null} location, transfer, user, key or lines is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsMissingValues() {
        assertValidationFailure(() -> new ReceiveTransferCommand(null, TRANSFER_ID, USER_ID, KEY, List.of()),
                String.format(MSG_REQUIRED, FIELD_LOCATION_ID));
        assertValidationFailure(() -> new ReceiveTransferCommand(LOCATION_ID, null, USER_ID, KEY, List.of()),
                String.format(MSG_REQUIRED, FIELD_TRANSFER_ID));
        assertValidationFailure(() -> new ReceiveTransferCommand(LOCATION_ID, TRANSFER_ID, null, KEY, List.of()),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new ReceiveTransferCommand(LOCATION_ID, TRANSFER_ID, USER_ID, null, List.of()),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
        assertValidationFailure(() -> new ReceiveTransferCommand(LOCATION_ID, TRANSFER_ID, USER_ID, KEY, null),
                String.format(MSG_REQUIRED, FIELD_LINES));
    }

    /**
     * Verifies too many short lines and a repeated product are rejected.
     */
    @Test
    void rejectsInvalidLines() {
        ReceivedLine line = new ReceivedLine(Ids.newId(), QTY);

        assertValidationFailure(
                () -> new ReceiveTransferCommand(LOCATION_ID, TRANSFER_ID, USER_ID, KEY, lines(MAX_TRANSFER_LINES + 1)),
                String.format(MSG_BETWEEN, FIELD_LINES, 0, MAX_TRANSFER_LINES, MAX_TRANSFER_LINES + 1));
        assertValidationFailure(
                () -> new ReceiveTransferCommand(LOCATION_ID, TRANSFER_ID, USER_ID, KEY, List.of(line, line)),
                String.format(DETAIL_PRODUCT_REPEATED, line.productId()));
    }

    /**
     * Builds {@code count} valid short lines of different products.
     *
     * @param count how many
     * @return the lines
     */
    private static List<ReceivedLine> lines(int count) {
        return IntStream.range(0, count).mapToObj(index -> new ReceivedLine(Ids.newId(), QTY)).toList();
    }
}
