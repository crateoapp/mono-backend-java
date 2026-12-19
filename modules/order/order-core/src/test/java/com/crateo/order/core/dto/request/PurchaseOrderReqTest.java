package com.crateo.order.core.dto.request;

import static com.crateo.order.core.OrderTestFixtures.NOTES;
import static com.crateo.order.core.OrderTestFixtures.QUANTITY;
import static com.crateo.order.core.OrderTestFixtures.UNIT_COST_MINOR;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_LINES;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_NOTES_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_QUANTITY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_UNIT_COST_MINOR;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_QUANTITY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_UNIT_COST_MINOR;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.order.core.model.PurchaseOrderLineInput;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tax.VatClass;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

/**
 * Tests the request bodies of purchase orders ({@code PurchaseOrderReq}, {@code PurchaseOrderUpdateReq},
 * {@code PurchaseOrderLineReq}, {@code PurchaseOrderVersionReq}): they validate, and convert to line inputs.
 */
class PurchaseOrderReqTest {

    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATOR_FACTORY.getValidator();
    private static final UUID SUPPLIER_ID = Ids.newId();
    private static final long VERSION = 4L;
    private static final long NEGATIVE_VERSION = -1L;
    private static final String FILLER = "a";

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void closeFactory() {
        VALIDATOR_FACTORY.close();
    }

    /**
     * Verifies a valid line request converts to the line input with the same values, with and without a VAT class.
     */
    @Test
    void convertsALine() {
        UUID productId = Ids.newId();
        UUID unitId = Ids.newId();

        PurchaseOrderLineInput withClass = new PurchaseOrderLineReq(productId, unitId, QUANTITY, UNIT_COST_MINOR,
                VatClass.EXEMPT).toInput();
        PurchaseOrderLineInput withoutClass = new PurchaseOrderLineReq(productId, unitId, QUANTITY, UNIT_COST_MINOR,
                null).toInput();

        assertThat(withClass).isEqualTo(new PurchaseOrderLineInput(productId, unitId, QUANTITY, UNIT_COST_MINOR,
                VatClass.EXEMPT));
        assertThat(withoutClass.vatClass()).isNull();
    }

    /**
     * Verifies a line with a missing ID, quantity or cost, or a quantity or cost outside its limits, is invalid; the
     * limits themselves pass.
     */
    @Test
    void validatesALine() {
        assertThat(VALIDATOR.validate(line(QUANTITY, UNIT_COST_MINOR))).isEmpty();
        assertThat(VALIDATOR.validate(line(MIN_QUANTITY, MIN_UNIT_COST_MINOR))).isEmpty();
        assertThat(VALIDATOR.validate(line(MAX_QUANTITY, MAX_UNIT_COST_MINOR))).isEmpty();
        assertThat(VALIDATOR.validate(line(MIN_QUANTITY - 1, UNIT_COST_MINOR))).hasSize(1);
        assertThat(VALIDATOR.validate(line(MAX_QUANTITY + 1, UNIT_COST_MINOR))).hasSize(1);
        assertThat(VALIDATOR.validate(line(QUANTITY, MIN_UNIT_COST_MINOR - 1))).hasSize(1);
        assertThat(VALIDATOR.validate(line(QUANTITY, MAX_UNIT_COST_MINOR + 1))).hasSize(1);
        assertThat(VALIDATOR.validate(new PurchaseOrderLineReq(null, null, null, null, null))).hasSize(4);
    }

    /**
     * Verifies a create body is valid with one line, converts its lines in order, and is invalid with no supplier, no
     * lines, too many lines, an invalid line or notes over the limit.
     */
    @Test
    void validatesACreateBody() {
        PurchaseOrderLineReq line = line(QUANTITY, UNIT_COST_MINOR);
        PurchaseOrderReq valid = new PurchaseOrderReq(SUPPLIER_ID, NOTES, List.of(line));

        assertThat(VALIDATOR.validate(valid)).isEmpty();
        assertThat(valid.toInputs()).containsExactly(line.toInput());
        assertThat(VALIDATOR.validate(new PurchaseOrderReq(null, null, List.of(line)))).hasSize(1);
        assertThat(VALIDATOR.validate(new PurchaseOrderReq(SUPPLIER_ID, null, List.of()))).hasSize(1);
        assertThat(VALIDATOR.validate(new PurchaseOrderReq(SUPPLIER_ID, null, tooManyLines()))).hasSize(1);
        assertThat(VALIDATOR.validate(new PurchaseOrderReq(SUPPLIER_ID, null,
                List.of(line(MAX_QUANTITY + 1, UNIT_COST_MINOR))))).hasSize(1);
        assertThat(VALIDATOR.validate(new PurchaseOrderReq(SUPPLIER_ID, StringUtils.repeat(FILLER,
                MAX_NOTES_LENGTH + 1), List.of(line)))).hasSize(1);
        assertThat(VALIDATOR.validate(new PurchaseOrderReq(SUPPLIER_ID, StringUtils.repeat(FILLER, MAX_NOTES_LENGTH),
                List.of(line)))).isEmpty();
    }

    /**
     * Verifies an update body is valid with a version and one line, converts its lines in order, and is invalid with no
     * version, a negative version, no supplier, no lines, too many lines or notes over the limit.
     */
    @Test
    void validatesAnUpdateBody() {
        PurchaseOrderLineReq line = line(QUANTITY, UNIT_COST_MINOR);
        PurchaseOrderUpdateReq valid = new PurchaseOrderUpdateReq(VERSION, SUPPLIER_ID, NOTES, List.of(line));

        assertThat(VALIDATOR.validate(valid)).isEmpty();
        assertThat(valid.toInputs()).containsExactly(line.toInput());
        assertThat(VALIDATOR.validate(new PurchaseOrderUpdateReq(null, SUPPLIER_ID, null, List.of(line)))).hasSize(1);
        assertThat(VALIDATOR.validate(new PurchaseOrderUpdateReq(NEGATIVE_VERSION, SUPPLIER_ID, null,
                List.of(line)))).hasSize(1);
        assertThat(VALIDATOR.validate(new PurchaseOrderUpdateReq(VERSION, null, null, List.of(line)))).hasSize(1);
        assertThat(VALIDATOR.validate(new PurchaseOrderUpdateReq(VERSION, SUPPLIER_ID, null, List.of()))).hasSize(1);
        assertThat(VALIDATOR.validate(new PurchaseOrderUpdateReq(VERSION, SUPPLIER_ID, null, tooManyLines())))
                .hasSize(1);
        assertThat(VALIDATOR.validate(new PurchaseOrderUpdateReq(VERSION, SUPPLIER_ID,
                StringUtils.repeat(FILLER, MAX_NOTES_LENGTH + 1), List.of(line)))).hasSize(1);
    }

    /**
     * Verifies a version body needs a version of zero or more.
     */
    @Test
    void validatesAVersionBody() {
        assertThat(VALIDATOR.validate(new PurchaseOrderVersionReq(0L))).isEmpty();
        assertThat(VALIDATOR.validate(new PurchaseOrderVersionReq(null))).hasSize(1);
        assertThat(VALIDATOR.validate(new PurchaseOrderVersionReq(NEGATIVE_VERSION))).hasSize(1);
    }

    /**
     * Builds a valid line request of {@code quantity} at {@code cost}.
     *
     * @param quantity the quantity
     * @param cost     kobo per unit
     * @return the line request
     */
    private static PurchaseOrderLineReq line(long quantity, long cost) {
        return new PurchaseOrderLineReq(Ids.newId(), Ids.newId(), quantity, cost, null);
    }

    /**
     * Builds one more line request than an order may hold.
     *
     * @return the lines
     */
    private static List<PurchaseOrderLineReq> tooManyLines() {
        return Stream.generate(() -> line(QUANTITY, UNIT_COST_MINOR)).limit(MAX_LINES + 1L).toList();
    }
}
