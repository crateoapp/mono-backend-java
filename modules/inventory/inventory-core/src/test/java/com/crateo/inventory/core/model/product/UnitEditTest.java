package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_SELL_PRICE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_UNIT_NAME_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code UnitEdit}: a valid edit is kept, its name normalized as stored, a price may be cleared, and
 * invalid arguments are refused.
 */
class UnitEditTest {

    private static final UUID PRODUCT_ID = Ids.newId();
    private static final UUID UNIT_ID = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final long BELOW_MIN_VERSION = MIN_AGGREGATE_VERSION - 1;
    private static final long NEGATIVE_AMOUNT = -1L;
    private static final String CHARACTER = "a";
    private static final String UNNORMALIZED_NAME = "  Crate \t ";

    /**
     * Verifies an edit keeps its price and gives its name trimmed, with single spaces.
     */
    @Test
    void normalizesTheName() {
        UnitEdit edit = new UnitEdit(PRODUCT_ID, UNIT_ID, VERSION, UPDATED_BY, UNNORMALIZED_NAME, PACK_SELL_PRICE);

        assertThat(edit.normalizedName()).isEqualTo(PACK_UNIT_NAME);
        assertThat(edit.sellPrice()).isEqualTo(PACK_SELL_PRICE);
    }

    /**
     * Verifies an edit may clear the price.
     */
    @Test
    void mayClearThePrice() {
        UnitEdit edit = new UnitEdit(PRODUCT_ID, UNIT_ID, VERSION, UPDATED_BY, PACK_UNIT_NAME, null);

        assertThat(edit.sellPrice()).isNull();
    }

    /**
     * Verifies a {@code null} ID or user, a negative version or price, or a blank or long name is rejected naming
     * it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        int length = MAX_UNIT_NAME_LENGTH + 1;
        String longName = CHARACTER.repeat(length);

        assertValidationFailure(() -> new UnitEdit(null, UNIT_ID, VERSION, UPDATED_BY, PACK_UNIT_NAME, null),
                String.format(MSG_REQUIRED, FIELD_PRODUCT_ID));
        assertValidationFailure(() -> new UnitEdit(PRODUCT_ID, null, VERSION, UPDATED_BY, PACK_UNIT_NAME, null),
                String.format(MSG_REQUIRED, FIELD_UNIT_ID));
        assertValidationFailure(() -> new UnitEdit(PRODUCT_ID, UNIT_ID, BELOW_MIN_VERSION, UPDATED_BY,
                PACK_UNIT_NAME, null), String.format(MSG_AT_LEAST, FIELD_VERSION, MIN_AGGREGATE_VERSION,
                BELOW_MIN_VERSION));
        assertValidationFailure(() -> new UnitEdit(PRODUCT_ID, UNIT_ID, VERSION, null, PACK_UNIT_NAME, null),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> new UnitEdit(PRODUCT_ID, UNIT_ID, VERSION, UPDATED_BY, BLANK, null),
                String.format(MSG_BLANK, FIELD_NAME));
        assertValidationFailure(() -> new UnitEdit(PRODUCT_ID, UNIT_ID, VERSION, UPDATED_BY, longName, null),
                String.format(MSG_MAX_LENGTH, FIELD_NAME, MAX_UNIT_NAME_LENGTH, length));
        assertValidationFailure(() -> new UnitEdit(PRODUCT_ID, UNIT_ID, VERSION, UPDATED_BY, PACK_UNIT_NAME,
                NEGATIVE_AMOUNT), String.format(MSG_AT_LEAST, FIELD_SELL_PRICE, MIN_AMOUNT, NEGATIVE_AMOUNT));
    }
}
