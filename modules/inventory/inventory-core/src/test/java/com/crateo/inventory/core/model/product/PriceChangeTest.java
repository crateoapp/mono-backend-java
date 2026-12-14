package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PRODUCT_ID;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code PriceChange}: the unit and both prices may be missing, the product may not.
 */
class PriceChangeTest {

    /**
     * Verifies a cost change, with no unit, and a first price, with no old one, are accepted.
     */
    @Test
    void unitAndPricesAreOptional() {
        PriceChange change = new PriceChange(Ids.newId(), null, null, BigDecimal.ONE);

        assertThat(change.unitId()).isNull();
        assertThat(change.oldPrice()).isNull();
    }

    /**
     * Verifies a {@code null} product is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullProduct() {
        assertValidationFailure(() -> new PriceChange(null, null, BigDecimal.ZERO, BigDecimal.ONE),
                String.format(MSG_REQUIRED, FIELD_PRODUCT_ID));
    }
}
