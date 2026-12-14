package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.InventoryTestFixtures.baseUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.packUnit;
import static com.crateo.inventory.core.constant.product.ProductConstants.BASE_UNIT_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_BASE_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_PACK_QTY;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code NewPackUnit}: a valid addition is kept, and invalid arguments or a unit holding fewer than 2
 * base units are refused.
 */
class NewPackUnitTest {

    private static final UUID PRODUCT_ID = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final long BELOW_MIN_VERSION = MIN_AGGREGATE_VERSION - 1;

    /**
     * Verifies an addition keeps the unit asked for.
     */
    @Test
    void keepsTheUnit() {
        NewPackUnit newPackUnit = new NewPackUnit(PRODUCT_ID, VERSION, UPDATED_BY, packUnit());

        assertThat(newPackUnit.unit()).isEqualTo(packUnit());
    }

    /**
     * Verifies a {@code null} product, user or unit, a negative version, or a unit of one base unit is rejected
     * naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new NewPackUnit(null, VERSION, UPDATED_BY, packUnit()),
                String.format(MSG_REQUIRED, FIELD_PRODUCT_ID));
        assertValidationFailure(() -> new NewPackUnit(PRODUCT_ID, BELOW_MIN_VERSION, UPDATED_BY, packUnit()),
                String.format(MSG_AT_LEAST, FIELD_VERSION, MIN_AGGREGATE_VERSION, BELOW_MIN_VERSION));
        assertValidationFailure(() -> new NewPackUnit(PRODUCT_ID, VERSION, null, packUnit()),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> new NewPackUnit(PRODUCT_ID, VERSION, UPDATED_BY, null),
                String.format(MSG_REQUIRED, FIELD_UNIT));
        assertValidationFailure(() -> new NewPackUnit(PRODUCT_ID, VERSION, UPDATED_BY, baseUnit()),
                String.format(MSG_AT_LEAST, FIELD_BASE_QTY, MIN_PACK_QTY, BASE_UNIT_QTY));
    }
}
