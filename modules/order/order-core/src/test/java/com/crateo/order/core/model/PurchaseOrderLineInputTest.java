package com.crateo.order.core.model;

import static com.crateo.order.core.OrderTestFixtures.QUANTITY;
import static com.crateo.order.core.OrderTestFixtures.UNIT_COST_MINOR;
import static com.crateo.order.core.OrderTestFixtures.assertValidationFailure;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_PRODUCT_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_QUANTITY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_UNIT_COST_MINOR;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_UNIT_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_QUANTITY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_UNIT_COST_MINOR;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_QUANTITY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_UNIT_COST_MINOR;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tax.VatClass;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code PurchaseOrderLineInput}: what it keeps and the values it refuses.
 */
class PurchaseOrderLineInputTest {

    private static final UUID PRODUCT_ID = Ids.newId();
    private static final UUID UNIT_ID = Ids.newId();

    /**
     * Verifies the record keeps its values, with and without a VAT class, and accepts both ends of each range.
     */
    @Test
    void keepsItsValues() {
        PurchaseOrderLineInput line = new PurchaseOrderLineInput(PRODUCT_ID, UNIT_ID, QUANTITY, UNIT_COST_MINOR,
                VatClass.EXEMPT);

        assertThat(line.productId()).isEqualTo(PRODUCT_ID);
        assertThat(line.unitId()).isEqualTo(UNIT_ID);
        assertThat(line.quantity()).isEqualTo(QUANTITY);
        assertThat(line.unitCostMinor()).isEqualTo(UNIT_COST_MINOR);
        assertThat(line.vatClass()).isEqualTo(VatClass.EXEMPT);
        assertThat(new PurchaseOrderLineInput(PRODUCT_ID, UNIT_ID, MIN_QUANTITY, MIN_UNIT_COST_MINOR, null)
                .vatClass()).isNull();
        assertThat(new PurchaseOrderLineInput(PRODUCT_ID, UNIT_ID, MAX_QUANTITY, MAX_UNIT_COST_MINOR, null)
                .quantity()).isEqualTo(MAX_QUANTITY);
    }

    /**
     * Verifies a {@code null} product or unit is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullIds() {
        assertValidationFailure(() -> new PurchaseOrderLineInput(null, UNIT_ID, QUANTITY, UNIT_COST_MINOR, null),
                String.format(MSG_REQUIRED, FIELD_PRODUCT_ID));
        assertValidationFailure(() -> new PurchaseOrderLineInput(PRODUCT_ID, null, QUANTITY, UNIT_COST_MINOR, null),
                String.format(MSG_REQUIRED, FIELD_UNIT_ID));
    }

    /**
     * Verifies a quantity below or above its limits is rejected with {@code MSG_BETWEEN}.
     */
    @Test
    void rejectsAQuantityOutOfRange() {
        long below = MIN_QUANTITY - 1;
        long above = MAX_QUANTITY + 1;
        assertValidationFailure(() -> new PurchaseOrderLineInput(PRODUCT_ID, UNIT_ID, below, UNIT_COST_MINOR, null),
                String.format(MSG_BETWEEN, FIELD_QUANTITY, MIN_QUANTITY, MAX_QUANTITY, below));
        assertValidationFailure(() -> new PurchaseOrderLineInput(PRODUCT_ID, UNIT_ID, above, UNIT_COST_MINOR, null),
                String.format(MSG_BETWEEN, FIELD_QUANTITY, MIN_QUANTITY, MAX_QUANTITY, above));
    }

    /**
     * Verifies a unit cost below or above its limits is rejected with {@code MSG_BETWEEN}.
     */
    @Test
    void rejectsAUnitCostOutOfRange() {
        long below = MIN_UNIT_COST_MINOR - 1;
        long above = MAX_UNIT_COST_MINOR + 1;
        assertValidationFailure(() -> new PurchaseOrderLineInput(PRODUCT_ID, UNIT_ID, QUANTITY, below, null),
                String.format(MSG_BETWEEN, FIELD_UNIT_COST_MINOR, MIN_UNIT_COST_MINOR, MAX_UNIT_COST_MINOR, below));
        assertValidationFailure(() -> new PurchaseOrderLineInput(PRODUCT_ID, UNIT_ID, QUANTITY, above, null),
                String.format(MSG_BETWEEN, FIELD_UNIT_COST_MINOR, MIN_UNIT_COST_MINOR, MAX_UNIT_COST_MINOR, above));
    }
}
