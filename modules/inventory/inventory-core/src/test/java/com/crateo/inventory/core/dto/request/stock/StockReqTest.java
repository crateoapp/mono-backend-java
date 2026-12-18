package com.crateo.inventory.core.dto.request.stock;

import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.StockTestFixtures.LONG_REASON_CHARACTER;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.StockTestFixtures.REASON;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_OPENING_LINES;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_REASON_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;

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
 * Tests the Jakarta constraints on the stock request bodies, which turn a bad body into a {@code 400}.
 */
class StockReqTest {

    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATOR_FACTORY.getValidator();
    private static final Long ZERO = 0L;
    private static final Long TOO_MANY = MAX_QTY + 1;
    private static final Long TOO_FEW = -MAX_QTY - 1;
    private static final Long NEGATIVE = -1L;
    private static final String TOO_LONG_REASON = LONG_REASON_CHARACTER.repeat(MAX_REASON_LENGTH + 1);
    private static final UUID ID = Ids.newId();
    private static final UUID PRODUCT_ID = Ids.newId();

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void closeFactory() {
        VALIDATOR_FACTORY.close();
    }

    /**
     * Verifies an opening line passes with a positive quantity and a zero or higher cost, and is refused with a
     * missing ID, a quantity out of range or missing, or a negative or missing cost.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void openingLineNeedsQuantityAndCost() {
        assertThat(VALIDATOR.validate(new OpeningLineReq(ID, ID, QTY, ZERO))).isEmpty();
        assertThat(VALIDATOR.validate(new OpeningLineReq(null, ID, QTY, ZERO))).isNotEmpty();
        assertThat(VALIDATOR.validate(new OpeningLineReq(ID, null, QTY, ZERO))).isNotEmpty();
        assertThat(VALIDATOR.validate(new OpeningLineReq(ID, ID, ZERO, ZERO))).isNotEmpty();
        assertThat(VALIDATOR.validate(new OpeningLineReq(ID, ID, TOO_MANY, ZERO))).isNotEmpty();
        assertThat(VALIDATOR.validate(new OpeningLineReq(ID, ID, null, ZERO))).isNotEmpty();
        assertThat(VALIDATOR.validate(new OpeningLineReq(ID, ID, QTY, NEGATIVE))).isNotEmpty();
        assertThat(VALIDATOR.validate(new OpeningLineReq(ID, ID, QTY, null))).isNotEmpty();
    }

    /**
     * Verifies an opening passes with up to {@code MAX_OPENING_LINES} lines, and is refused without a location, with
     * no lines, too many, a missing line, or a bad line.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void openingNeedsLocationAndLines() {
        OpeningLineReq line = new OpeningLineReq(ID, ID, QTY, ZERO);
        OpeningLineReq badLine = new OpeningLineReq(ID, ID, ZERO, ZERO);

        assertThat(VALIDATOR.validate(new OpeningReq(ID, List.of(line)))).isEmpty();
        assertThat(VALIDATOR.validate(new OpeningReq(ID, Collections.nCopies(MAX_OPENING_LINES, line)))).isEmpty();
        assertThat(VALIDATOR.validate(new OpeningReq(null, List.of(line)))).isNotEmpty();
        assertThat(VALIDATOR.validate(new OpeningReq(ID, null))).isNotEmpty();
        assertThat(VALIDATOR.validate(new OpeningReq(ID, List.of()))).isNotEmpty();
        assertThat(VALIDATOR.validate(new OpeningReq(ID, Collections.nCopies(MAX_OPENING_LINES + 1, line))))
                .isNotEmpty();
        assertThat(VALIDATOR.validate(new OpeningReq(ID, Collections.singletonList(null)))).isNotEmpty();
        assertThat(VALIDATOR.validate(new OpeningReq(ID, List.of(badLine)))).isNotEmpty();
    }

    /**
     * Verifies an adjustment passes with a signed quantity in range and a reason, and is refused with a missing ID,
     * a zero-bounds breach either way, a missing quantity, or a blank, missing or long reason.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void adjustmentNeedsSignedQuantityAndReason() {
        assertThat(VALIDATOR.validate(new AdjustmentReq(ID, ID, ID, QTY, REASON))).isEmpty();
        assertThat(VALIDATOR.validate(new AdjustmentReq(ID, ID, ID, NEGATIVE, REASON))).isEmpty();
        assertThat(VALIDATOR.validate(new AdjustmentReq(null, ID, ID, QTY, REASON))).isNotEmpty();
        assertThat(VALIDATOR.validate(new AdjustmentReq(ID, null, ID, QTY, REASON))).isNotEmpty();
        assertThat(VALIDATOR.validate(new AdjustmentReq(ID, ID, null, QTY, REASON))).isNotEmpty();
        assertThat(VALIDATOR.validate(new AdjustmentReq(ID, ID, ID, TOO_MANY, REASON))).isNotEmpty();
        assertThat(VALIDATOR.validate(new AdjustmentReq(ID, ID, ID, TOO_FEW, REASON))).isNotEmpty();
        assertThat(VALIDATOR.validate(new AdjustmentReq(ID, ID, ID, null, REASON))).isNotEmpty();
        assertThat(VALIDATOR.validate(new AdjustmentReq(ID, ID, ID, QTY, BLANK))).isNotEmpty();
        assertThat(VALIDATOR.validate(new AdjustmentReq(ID, ID, ID, QTY, null))).isNotEmpty();
        assertThat(VALIDATOR.validate(new AdjustmentReq(ID, ID, ID, QTY, TOO_LONG_REASON))).isNotEmpty();
    }

    /**
     * Verifies a write-off passes with a positive quantity and a reason, and is refused with a missing ID, a zero,
     * negative, too large or missing quantity, or a blank, missing or long reason.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void writeOffNeedsPositiveQuantityAndReason() {
        assertThat(VALIDATOR.validate(new WriteOffReq(ID, ID, ID, QTY, REASON))).isEmpty();
        assertThat(VALIDATOR.validate(new WriteOffReq(null, ID, ID, QTY, REASON))).isNotEmpty();
        assertThat(VALIDATOR.validate(new WriteOffReq(ID, null, ID, QTY, REASON))).isNotEmpty();
        assertThat(VALIDATOR.validate(new WriteOffReq(ID, ID, null, QTY, REASON))).isNotEmpty();
        assertThat(VALIDATOR.validate(new WriteOffReq(ID, ID, ID, ZERO, REASON))).isNotEmpty();
        assertThat(VALIDATOR.validate(new WriteOffReq(ID, ID, ID, NEGATIVE, REASON))).isNotEmpty();
        assertThat(VALIDATOR.validate(new WriteOffReq(ID, ID, ID, TOO_MANY, REASON))).isNotEmpty();
        assertThat(VALIDATOR.validate(new WriteOffReq(ID, ID, ID, null, REASON))).isNotEmpty();
        assertThat(VALIDATOR.validate(new WriteOffReq(ID, ID, ID, QTY, BLANK))).isNotEmpty();
        assertThat(VALIDATOR.validate(new WriteOffReq(ID, ID, ID, QTY, null))).isNotEmpty();
        assertThat(VALIDATOR.validate(new WriteOffReq(ID, ID, ID, QTY, TOO_LONG_REASON))).isNotEmpty();
    }

    /**
     * Verifies a reversal body passes with no reason or one within the limit, and is refused with a long one.
     */
    @Test
    void reversalReasonIsOptional() {
        assertThat(VALIDATOR.validate(new ReversalReq(null))).isEmpty();
        assertThat(VALIDATOR.validate(new ReversalReq(REASON))).isEmpty();
        assertThat(VALIDATOR.validate(new ReversalReq(TOO_LONG_REASON))).isNotEmpty();
    }

    /**
     * Verifies the balance query keeps its filters and is refused without a location.
     */
    @Test
    void balanceQueryNeedsALocation() {
        BalancePageReq query = new BalancePageReq();
        assertThat(VALIDATOR.validate(query)).isNotEmpty();

        query.setLocationId(ID);
        query.setProductId(PRODUCT_ID);

        assertThat(VALIDATOR.validate(query)).isEmpty();
        assertThat(query.getLocationId()).isEqualTo(ID);
        assertThat(query.getProductId()).isEqualTo(PRODUCT_ID);
    }
}
