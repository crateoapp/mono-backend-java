package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.InventoryTestFixtures.PACK_QTY;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.InventoryTestFixtures.packUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.product;
import static com.crateo.inventory.core.constant.ProductConstants.FIELD_PRODUCT;
import static com.crateo.inventory.core.constant.ProductConstants.FIELD_UNIT;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the {@code ProductUnit} entity: what its constructor stores and the arguments it refuses.
 */
class ProductUnitTest {

    private static final UUID BUSINESS_ID = Ids.newId();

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
}
