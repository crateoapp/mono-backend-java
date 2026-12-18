package com.crateo.inventory.core.dto.request.transfer;

import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.StockTestFixtures.LONG_REASON_CHARACTER;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.TransferTestFixtures.NOTE;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.MAX_NOTE_LENGTH;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.MAX_TRANSFER_LINES;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.MIN_RECEIVED_QTY;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.enums.TransferStatus;
import com.crateo.platform.contracts.id.Ids;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

/**
 * Tests the Jakarta constraints on the transfer request bodies, which turn a bad body into a {@code 400}, and the
 * status filter of the transfer list.
 */
class TransferReqTest {

    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATOR_FACTORY.getValidator();
    private static final Long ZERO = 0L;
    private static final Long TOO_MANY = MAX_QTY + 1;
    private static final Long NEGATIVE = -1L;
    private static final String TOO_LONG_NOTE = LONG_REASON_CHARACTER.repeat(MAX_NOTE_LENGTH + 1);
    private static final UUID ID = Ids.newId();

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void closeFactory() {
        VALIDATOR_FACTORY.close();
    }

    /**
     * Verifies a send line passes with a positive quantity and is refused with a missing ID or a quantity missing or
     * out of range.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void sendLineNeedsQuantity() {
        assertThat(VALIDATOR.validate(new TransferLineReq(ID, ID, QTY))).isEmpty();
        assertThat(VALIDATOR.validate(new TransferLineReq(null, ID, QTY))).isNotEmpty();
        assertThat(VALIDATOR.validate(new TransferLineReq(ID, null, QTY))).isNotEmpty();
        assertThat(VALIDATOR.validate(new TransferLineReq(ID, ID, ZERO))).isNotEmpty();
        assertThat(VALIDATOR.validate(new TransferLineReq(ID, ID, TOO_MANY))).isNotEmpty();
        assertThat(VALIDATOR.validate(new TransferLineReq(ID, ID, null))).isNotEmpty();
    }

    /**
     * Verifies a send passes with or without a note and up to {@code MAX_TRANSFER_LINES} lines, and is refused
     * without a location, with a too long note, no lines, too many, a missing line, or a bad line.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void sendNeedsLocationsAndLines() {
        TransferLineReq line = new TransferLineReq(ID, ID, QTY);
        TransferLineReq badLine = new TransferLineReq(ID, ID, ZERO);

        assertThat(VALIDATOR.validate(new SendTransferReq(ID, ID, NOTE, List.of(line)))).isEmpty();
        assertThat(VALIDATOR.validate(new SendTransferReq(ID, ID, null, List.of(line)))).isEmpty();
        assertThat(VALIDATOR.validate(new SendTransferReq(ID, ID, BLANK, lines(MAX_TRANSFER_LINES)))).isEmpty();
        assertThat(VALIDATOR.validate(new SendTransferReq(null, ID, NOTE, List.of(line)))).isNotEmpty();
        assertThat(VALIDATOR.validate(new SendTransferReq(ID, null, NOTE, List.of(line)))).isNotEmpty();
        assertThat(VALIDATOR.validate(new SendTransferReq(ID, ID, TOO_LONG_NOTE, List.of(line)))).isNotEmpty();
        assertThat(VALIDATOR.validate(new SendTransferReq(ID, ID, NOTE, null))).isNotEmpty();
        assertThat(VALIDATOR.validate(new SendTransferReq(ID, ID, NOTE, List.of()))).isNotEmpty();
        assertThat(VALIDATOR.validate(new SendTransferReq(ID, ID, NOTE, lines(MAX_TRANSFER_LINES + 1))))
                .isNotEmpty();
        assertThat(VALIDATOR.validate(new SendTransferReq(ID, ID, NOTE, Collections.singletonList(null))))
                .isNotEmpty();
        assertThat(VALIDATOR.validate(new SendTransferReq(ID, ID, NOTE, List.of(badLine)))).isNotEmpty();
    }

    /**
     * Verifies a short line passes with zero or a positive quantity and is refused with a missing ID, a negative or
     * too large quantity, or no quantity.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void shortLineNeedsAQuantity() {
        assertThat(VALIDATOR.validate(new ReceivedLineReq(ID, MIN_RECEIVED_QTY))).isEmpty();
        assertThat(VALIDATOR.validate(new ReceivedLineReq(ID, QTY))).isEmpty();
        assertThat(VALIDATOR.validate(new ReceivedLineReq(null, QTY))).isNotEmpty();
        assertThat(VALIDATOR.validate(new ReceivedLineReq(ID, NEGATIVE))).isNotEmpty();
        assertThat(VALIDATOR.validate(new ReceivedLineReq(ID, TOO_MANY))).isNotEmpty();
        assertThat(VALIDATOR.validate(new ReceivedLineReq(ID, null))).isNotEmpty();
    }

    /**
     * Verifies a receipt passes with no short lines at all, with some, and is refused with too many or a bad one.
     */
    @Test
    void receiptShortLinesAreOptional() {
        ReceivedLineReq line = new ReceivedLineReq(ID, QTY);
        ReceivedLineReq badLine = new ReceivedLineReq(ID, NEGATIVE);

        assertThat(VALIDATOR.validate(new ReceiveTransferReq(null))).isEmpty();
        assertThat(VALIDATOR.validate(new ReceiveTransferReq(List.of()))).isEmpty();
        assertThat(VALIDATOR.validate(new ReceiveTransferReq(List.of(line)))).isEmpty();
        assertThat(VALIDATOR.validate(new ReceiveTransferReq(
                Collections.nCopies(MAX_TRANSFER_LINES + 1, line)))).isNotEmpty();
        assertThat(VALIDATOR.validate(new ReceiveTransferReq(List.of(badLine)))).isNotEmpty();
    }

    /**
     * Verifies the list's status filter is empty until set, and can be cleared.
     */
    @Test
    void pageStatusFilter() {
        TransferPageReq query = new TransferPageReq();
        assertThat(query.getStatus()).isNull();

        query.setStatus(TransferStatus.SENT);
        assertThat(query.getStatus()).isEqualTo(TransferStatus.SENT);

        query.setStatus(null);
        assertThat(query.getStatus()).isNull();
    }

    /**
     * Builds {@code count} valid send lines.
     *
     * @param count how many
     * @return the lines
     */
    private static List<TransferLineReq> lines(int count) {
        return Collections.nCopies(count, new TransferLineReq(ID, ID, QTY));
    }
}
