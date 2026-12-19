package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.StockTestFixtures.UNIT_COST;
import static com.crateo.inventory.core.TransferTestFixtures.NOTE;
import static com.crateo.inventory.core.TransferTestFixtures.SENT_BASE;
import static com.crateo.inventory.core.TransferTestFixtures.SENT_PACKS;
import static com.crateo.inventory.core.TransferTestFixtures.newLine;
import static com.crateo.inventory.core.TransferTestFixtures.sendCommand;
import static com.crateo.inventory.core.TransferTestFixtures.transfer;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_REQUEST;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.FIELD_LINE;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.FIELD_RECEIVED_QTY;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.inventory.core.enums.TransferStatus;
import com.crateo.inventory.core.model.transfer.NewTransferLine;
import com.crateo.inventory.core.model.transfer.SendTransferCommand;
import com.crateo.platform.contracts.id.Ids;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StockTransfer} and its lines: a transfer starts in transit, takes lines, and is marked
 * received with what arrived of each line; its constructor and methods refuse missing and impossible values.
 */
class StockTransferTest {

    private static final UUID ID = Ids.newId();
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID FROM_ID = Ids.newId();
    private static final UUID TO_ID = Ids.newId();
    private static final UUID RECEIVER_ID = Ids.newId();
    private static final Instant RECEIVED_AT = NOW.plusSeconds(3_600L);
    private static final long ARRIVED_BASE = SENT_BASE - 5L;

    private final UUID productId = Ids.newId();
    private final NewTransferLine line = newLine(productId);

    /**
     * Verifies a new transfer copies the command, is in transit, and has no lines and no receipt yet.
     */
    @Test
    void startsInTransit() {
        SendTransferCommand command = sendCommand(FROM_ID, TO_ID, line);

        StockTransfer transfer = new StockTransfer(ID, BUSINESS_ID, command, NOW);

        assertThat(transfer.getId()).isEqualTo(ID);
        assertThat(transfer.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(transfer.getFromLocationId()).isEqualTo(FROM_ID);
        assertThat(transfer.getToLocationId()).isEqualTo(TO_ID);
        assertThat(transfer.getStatus()).isEqualTo(TransferStatus.SENT);
        assertThat(transfer.getNote()).isEqualTo(NOTE);
        assertThat(transfer.getSentBy()).isEqualTo(command.userId());
        assertThat(transfer.getSentAt()).isEqualTo(NOW);
        assertThat(transfer.getReceivedBy()).isNull();
        assertThat(transfer.getReceivedAt()).isNull();
        assertThat(transfer.getVersion()).isZero();
        assertThat(transfer.getLines()).isEmpty();
    }

    /**
     * Verifies {@code addLine} adds a line that copies the product, unit, quantities and cost, and has not arrived.
     */
    @Test
    void addsALine() {
        StockTransfer transfer = new StockTransfer(ID, BUSINESS_ID, sendCommand(FROM_ID, TO_ID, line), NOW);
        UUID lineId = Ids.newId();

        transfer.addLine(lineId, line);

        assertThat(transfer.getLines()).singleElement().satisfies(added -> {
            assertThat(added.getId()).isEqualTo(lineId);
            assertThat(added.getProductId()).isEqualTo(productId);
            assertThat(added.getEnteredUnitId()).isEqualTo(line.unitId());
            assertThat(added.getEnteredQty()).isEqualTo(SENT_PACKS);
            assertThat(added.getQtyBaseSent()).isEqualTo(SENT_BASE);
            assertThat(added.getUnitCost()).isEqualTo(UNIT_COST);
            assertThat(added.getQtyBaseReceived()).isNull();
            assertThat(added.getQtyBaseLost()).isZero();
        });
    }

    /**
     * Verifies the lines are returned as a copy that cannot change the transfer.
     */
    @Test
    void linesCannotBeChangedFromOutside() {
        StockTransfer transfer = transfer(BUSINESS_ID, FROM_ID, TO_ID, line);

        List<StockTransferLine> lines = transfer.getLines();

        assertThatThrownBy(lines::clear).isInstanceOf(UnsupportedOperationException.class);
        assertThat(transfer.getLines()).hasSize(1);
    }

    /**
     * Verifies a line with a {@code null} ID or line is rejected naming it.
     */
    @Test
    void rejectsAMissingLineValue() {
        StockTransfer transfer = new StockTransfer(ID, BUSINESS_ID, sendCommand(FROM_ID, TO_ID, line), NOW);

        assertValidationFailure(() -> transfer.addLine(null, line), String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> transfer.addLine(Ids.newId(), null), String.format(MSG_REQUIRED, FIELD_LINE));
    }

    /**
     * Verifies marking received records who and when, takes the quantity given for a line, and counts a line not
     * given as arrived in full.
     */
    @Test
    void marksTheTransferReceived() {
        NewTransferLine otherLine = newLine(Ids.newId());
        StockTransfer transfer = transfer(BUSINESS_ID, FROM_ID, TO_ID, line, otherLine);

        transfer.markReceived(RECEIVER_ID, RECEIVED_AT, Map.of(productId, ARRIVED_BASE));

        assertThat(transfer.getStatus()).isEqualTo(TransferStatus.RECEIVED);
        assertThat(transfer.getReceivedBy()).isEqualTo(RECEIVER_ID);
        assertThat(transfer.getReceivedAt()).isEqualTo(RECEIVED_AT);
        StockTransferLine shortLine = lineOf(transfer, productId);
        assertThat(shortLine.getQtyBaseReceived()).isEqualTo(ARRIVED_BASE);
        assertThat(shortLine.getQtyBaseLost()).isEqualTo(SENT_BASE - ARRIVED_BASE);
        StockTransferLine full = lineOf(transfer, otherLine.productId());
        assertThat(full.getQtyBaseReceived()).isEqualTo(SENT_BASE);
        assertThat(full.getQtyBaseLost()).isZero();
    }

    /**
     * Verifies nothing arriving, and everything arriving, are accepted for a line.
     */
    @Test
    void acceptsTheQuantityLimitsOfALine() {
        StockTransfer none = transfer(BUSINESS_ID, FROM_ID, TO_ID, line);
        StockTransfer all = transfer(BUSINESS_ID, FROM_ID, TO_ID, line);

        none.markReceived(RECEIVER_ID, RECEIVED_AT, Map.of(productId, 0L));
        all.markReceived(RECEIVER_ID, RECEIVED_AT, Map.of(productId, SENT_BASE));

        assertThat(lineOf(none, productId).getQtyBaseLost()).isEqualTo(SENT_BASE);
        assertThat(lineOf(all, productId).getQtyBaseLost()).isZero();
    }

    /**
     * Verifies more arriving than was sent, or a negative quantity, is rejected naming the field.
     */
    @Test
    void rejectsAnImpossibleReceivedQuantity() {
        StockTransfer transfer = transfer(BUSINESS_ID, FROM_ID, TO_ID, line);

        assertValidationFailure(() -> transfer.markReceived(RECEIVER_ID, RECEIVED_AT, Map.of(productId, SENT_BASE + 1)),
                String.format(MSG_BETWEEN, FIELD_RECEIVED_QTY, 0L, SENT_BASE, SENT_BASE + 1));
        assertValidationFailure(() -> transfer.markReceived(RECEIVER_ID, RECEIVED_AT, Map.of(productId, -1L)),
                String.format(MSG_BETWEEN, FIELD_RECEIVED_QTY, 0L, SENT_BASE, -1L));
    }

    /**
     * Verifies marking received with a {@code null} user, time or quantities is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsMissingReceiptValues() {
        StockTransfer transfer = transfer(BUSINESS_ID, FROM_ID, TO_ID, line);

        assertValidationFailure(() -> transfer.markReceived(null, RECEIVED_AT, Map.of()),
                String.format(MSG_REQUIRED, FIELD_USER_ID));
        assertValidationFailure(() -> transfer.markReceived(RECEIVER_ID, null, Map.of()),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertValidationFailure(() -> transfer.markReceived(RECEIVER_ID, RECEIVED_AT, null),
                String.format(MSG_REQUIRED, FIELD_RECEIVED_QTY));
    }

    /**
     * Verifies a {@code null} ID, business, command or time is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        SendTransferCommand command = sendCommand(FROM_ID, TO_ID, line);

        assertValidationFailure(() -> new StockTransfer(null, BUSINESS_ID, command, NOW),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new StockTransfer(ID, null, command, NOW),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new StockTransfer(ID, BUSINESS_ID, null, NOW),
                String.format(MSG_REQUIRED, FIELD_REQUEST));
        assertValidationFailure(() -> new StockTransfer(ID, BUSINESS_ID, command, null),
                String.format(MSG_REQUIRED, FIELD_NOW));
    }

    /**
     * Finds the line of {@code productId}.
     *
     * @param transfer  the transfer
     * @param productId the product
     * @return the line
     */
    private static StockTransferLine lineOf(StockTransfer transfer, UUID productId) {
        return transfer.getLines().stream()
                .filter(candidate -> candidate.getProductId().equals(productId))
                .findFirst()
                .orElseThrow();
    }
}
