package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.InventoryTestFixtures.BASE_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.BASE_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.product.ProductConstants.BASE_UNIT_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_BASE_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_SELL_PRICE;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_UNIT_NAME_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code NewUnit}: the optional price, the arguments its constructor refuses, and {@code normalized}.
 */
class NewUnitTest {

    private static final String CHARACTER = "a";
    private static final long NO_QUANTITY = 0L;
    private static final long NEGATIVE_AMOUNT = -1L;
    private static final String UNNORMALIZED_NAME = "  Bottle \t ";

    /**
     * Verifies a unit may have no selling price yet.
     */
    @Test
    void sellPriceIsOptional() {
        NewUnit unit = new NewUnit(BASE_UNIT_NAME, BASE_UNIT_QTY, null);

        assertThat(unit.sellPrice()).isNull();
    }

    /**
     * Verifies a blank or too long name, a quantity below {@code BASE_UNIT_QTY}, or a negative price is rejected
     * naming the field.
     */
    @Test
    void rejectsInvalidArguments() {
        int length = MAX_UNIT_NAME_LENGTH + 1;
        String longName = CHARACTER.repeat(length);

        assertValidationFailure(() -> new NewUnit(BLANK, BASE_UNIT_QTY, BASE_SELL_PRICE),
                String.format(MSG_BLANK, FIELD_NAME));
        assertValidationFailure(() -> new NewUnit(longName, BASE_UNIT_QTY, BASE_SELL_PRICE),
                String.format(MSG_MAX_LENGTH, FIELD_NAME, MAX_UNIT_NAME_LENGTH, length));
        assertValidationFailure(() -> new NewUnit(BASE_UNIT_NAME, NO_QUANTITY, BASE_SELL_PRICE),
                String.format(MSG_AT_LEAST, FIELD_BASE_QTY, BASE_UNIT_QTY, NO_QUANTITY));
        assertValidationFailure(() -> new NewUnit(BASE_UNIT_NAME, BASE_UNIT_QTY, NEGATIVE_AMOUNT),
                String.format(MSG_AT_LEAST, FIELD_SELL_PRICE, MIN_AMOUNT, NEGATIVE_AMOUNT));
    }

    /**
     * Verifies {@code normalized} collapses the name's spaces and keeps the quantity and price.
     */
    @Test
    void normalizedCollapsesTheName() {
        NewUnit unit = new NewUnit(UNNORMALIZED_NAME, BASE_UNIT_QTY, BASE_SELL_PRICE);

        assertThat(unit.normalized()).isEqualTo(new NewUnit(BASE_UNIT_NAME, BASE_UNIT_QTY, BASE_SELL_PRICE));
    }
}
