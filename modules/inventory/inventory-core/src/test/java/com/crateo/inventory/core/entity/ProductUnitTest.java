package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_QTY;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.InventoryTestFixtures.baseUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.packUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.product;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PRODUCT;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_SELL_PRICE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_UNIT_NAME_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the {@code ProductUnit} entity: what its constructor stores, its rename, reprice and (de)activation,
 * and the arguments it refuses.
 */
class ProductUnitTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final String NEW_NAME = "Carton";
    private static final String CHARACTER = "a";
    private static final long NEW_PRICE = 720_000L;
    private static final long NEGATIVE_AMOUNT = -1L;

    /**
     * Verifies a new unit holds its name, quantity and price, starts active, and is new.
     */
    @Test
    void storesWhatItIsGiven() {
        UUID id = Ids.newId();

        ProductUnit unit = new ProductUnit(id, product(BUSINESS_ID), packUnit());

        assertThat(unit.getId()).isEqualTo(id);
        assertThat(unit.getName()).isEqualTo(PACK_UNIT_NAME);
        assertThat(unit.getBaseQty()).isEqualTo(PACK_QTY);
        assertThat(unit.getSellPrice()).isEqualTo(PACK_SELL_PRICE);
        assertThat(unit.isActive()).isTrue();
        assertThat(unit.isNew()).isTrue();
    }

    /**
     * Verifies a {@code null} ID, product or unit is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        Product product = product(BUSINESS_ID);

        assertValidationFailure(() -> new ProductUnit(null, product, packUnit()),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new ProductUnit(Ids.newId(), null, packUnit()),
                String.format(MSG_REQUIRED, FIELD_PRODUCT));
        assertValidationFailure(() -> new ProductUnit(Ids.newId(), product, null),
                String.format(MSG_REQUIRED, FIELD_UNIT));
    }

    /**
     * Verifies {@code rename} stores the new name and refuses a blank or long one, keeping the old.
     */
    @Test
    void renameStoresTheName() {
        ProductUnit unit = new ProductUnit(Ids.newId(), product(BUSINESS_ID), packUnit());
        int length = MAX_UNIT_NAME_LENGTH + 1;
        String longName = CHARACTER.repeat(length);

        unit.rename(NEW_NAME);

        assertThat(unit.getName()).isEqualTo(NEW_NAME);
        assertValidationFailure(() -> unit.rename(BLANK), String.format(MSG_BLANK, FIELD_NAME));
        assertValidationFailure(() -> unit.rename(longName),
                String.format(MSG_MAX_LENGTH, FIELD_NAME, MAX_UNIT_NAME_LENGTH, length));
        assertThat(unit.getName()).isEqualTo(NEW_NAME);
    }

    /**
     * Verifies {@code changeSellPrice} sets and clears the price and refuses a negative one, keeping the old.
     */
    @Test
    void changeSellPriceSetsAndClears() {
        ProductUnit unit = new ProductUnit(Ids.newId(), product(BUSINESS_ID), packUnit());

        unit.changeSellPrice(NEW_PRICE);
        Long afterSetting = unit.getSellPrice();
        unit.changeSellPrice(null);

        assertThat(afterSetting).isEqualTo(NEW_PRICE);
        assertThat(unit.getSellPrice()).isNull();
        assertValidationFailure(() -> unit.changeSellPrice(NEGATIVE_AMOUNT),
                String.format(MSG_AT_LEAST, FIELD_SELL_PRICE, MIN_AMOUNT, NEGATIVE_AMOUNT));
        assertThat(unit.getSellPrice()).isNull();
    }

    /**
     * Verifies {@code changeActive} deactivates and reactivates.
     */
    @Test
    void changeActiveStoresTheState() {
        ProductUnit unit = new ProductUnit(Ids.newId(), product(BUSINESS_ID), packUnit());

        unit.changeActive(false);
        boolean afterDeactivation = unit.isActive();
        unit.changeActive(true);

        assertThat(afterDeactivation).isFalse();
        assertThat(unit.isActive()).isTrue();
    }

    /**
     * Verifies {@code isBase} is true only for the unit holding one base unit.
     */
    @Test
    void isBaseOnlyForTheBaseUnit() {
        Product product = product(BUSINESS_ID);

        assertThat(new ProductUnit(Ids.newId(), product, baseUnit()).isBase()).isTrue();
        assertThat(new ProductUnit(Ids.newId(), product, packUnit()).isBase()).isFalse();
    }
}
