package com.crateo.inventory.core.dto.request.product;

import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_QTY;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.constant.product.ProductConstants.BASE_UNIT_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_UNIT_NAME_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

/**
 * Tests the Jakarta constraints on {@code UnitReq} and {@code UnitUpdateReq}, which turn a bad body into a
 * {@code 400}.
 */
class UnitReqTest {

    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATOR_FACTORY.getValidator();
    private static final Long NEGATIVE = -1L;
    private static final String NAME_CHARACTER = "a";
    private static final String TOO_LONG_NAME = NAME_CHARACTER.repeat(MAX_UNIT_NAME_LENGTH + 1);

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void closeFactory() {
        VALIDATOR_FACTORY.close();
    }

    /**
     * Verifies an add body passes with or without a price, and is refused without a version, with a blank or long
     * name, a quantity below 2 or missing, or a negative price.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void addBodyNeedsAPackUnit() {
        assertThat(VALIDATOR.validate(new UnitReq(VERSION, PACK_UNIT_NAME, PACK_QTY, PACK_SELL_PRICE))).isEmpty();
        assertThat(VALIDATOR.validate(new UnitReq(VERSION, PACK_UNIT_NAME, PACK_QTY, null))).isEmpty();
        assertThat(VALIDATOR.validate(new UnitReq(null, PACK_UNIT_NAME, PACK_QTY, null))).isNotEmpty();
        assertThat(VALIDATOR.validate(new UnitReq(NEGATIVE, PACK_UNIT_NAME, PACK_QTY, null))).isNotEmpty();
        assertThat(VALIDATOR.validate(new UnitReq(VERSION, BLANK, PACK_QTY, null))).isNotEmpty();
        assertThat(VALIDATOR.validate(new UnitReq(VERSION, TOO_LONG_NAME, PACK_QTY, null))).isNotEmpty();
        assertThat(VALIDATOR.validate(new UnitReq(VERSION, PACK_UNIT_NAME, BASE_UNIT_QTY, null))).isNotEmpty();
        assertThat(VALIDATOR.validate(new UnitReq(VERSION, PACK_UNIT_NAME, null, null))).isNotEmpty();
        assertThat(VALIDATOR.validate(new UnitReq(VERSION, PACK_UNIT_NAME, PACK_QTY, NEGATIVE))).isNotEmpty();
    }

    /**
     * Verifies an update body passes with or without a price, and is refused without a version, with a blank or
     * long name, or a negative price.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void updateBodyNeedsVersionAndName() {
        assertThat(VALIDATOR.validate(new UnitUpdateReq(VERSION, PACK_UNIT_NAME, PACK_SELL_PRICE))).isEmpty();
        assertThat(VALIDATOR.validate(new UnitUpdateReq(VERSION, PACK_UNIT_NAME, null))).isEmpty();
        assertThat(VALIDATOR.validate(new UnitUpdateReq(null, PACK_UNIT_NAME, null))).isNotEmpty();
        assertThat(VALIDATOR.validate(new UnitUpdateReq(NEGATIVE, PACK_UNIT_NAME, null))).isNotEmpty();
        assertThat(VALIDATOR.validate(new UnitUpdateReq(VERSION, BLANK, null))).isNotEmpty();
        assertThat(VALIDATOR.validate(new UnitUpdateReq(VERSION, TOO_LONG_NAME, null))).isNotEmpty();
        assertThat(VALIDATOR.validate(new UnitUpdateReq(VERSION, PACK_UNIT_NAME, NEGATIVE))).isNotEmpty();
    }
}
