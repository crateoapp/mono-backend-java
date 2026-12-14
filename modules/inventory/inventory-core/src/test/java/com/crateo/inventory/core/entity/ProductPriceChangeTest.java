package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.InventoryTestFixtures.COST_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PRICE_CHANGE;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.model.product.PriceChange;
import com.crateo.platform.contracts.id.Ids;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the {@code ProductPriceChange} entity: what its constructor stores and the arguments it refuses.
 */
class ProductPriceChangeTest {

    private static final UUID ID = Ids.newId();
    private static final UUID CREATED_BY = Ids.newId();
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID PRODUCT_ID = Ids.newId();
    private static final UUID UNIT_ID = Ids.newId();
    private static final BigDecimal OLD_PRICE = BigDecimal.valueOf(COST_PRICE);
    private static final BigDecimal NEW_PRICE = OLD_PRICE.add(BigDecimal.TEN);
    private static final PriceChange CHANGE = new PriceChange(PRODUCT_ID, UNIT_ID, OLD_PRICE, NEW_PRICE);

    /**
     * Verifies a change holds the product, unit, both prices, the user and the time.
     */
    @Test
    void storesWhatItIsGiven() {
        ProductPriceChange change = new ProductPriceChange(ID, NOW, CREATED_BY, BUSINESS_ID, CHANGE);

        assertThat(change.getId()).isEqualTo(ID);
        assertThat(change.getProductId()).isEqualTo(PRODUCT_ID);
        assertThat(change.getUnitId()).isEqualTo(UNIT_ID);
        assertThat(change.getOldPrice()).isEqualTo(OLD_PRICE);
        assertThat(change.getNewPrice()).isEqualTo(NEW_PRICE);
        assertThat(change.getCreatedBy()).isEqualTo(CREATED_BY);
        assertThat(change.getCreatedAt()).isEqualTo(NOW);
        assertThat(change.isNew()).isTrue();
    }

    /**
     * Verifies a {@code null} ID, time, creator, business or change is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertValidationFailure(() -> new ProductPriceChange(null, NOW, CREATED_BY, BUSINESS_ID, CHANGE),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new ProductPriceChange(ID, null, CREATED_BY, BUSINESS_ID, CHANGE),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertValidationFailure(() -> new ProductPriceChange(ID, NOW, null, BUSINESS_ID, CHANGE),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new ProductPriceChange(ID, NOW, CREATED_BY, null, CHANGE),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new ProductPriceChange(ID, NOW, CREATED_BY, BUSINESS_ID, null),
                String.format(MSG_REQUIRED, FIELD_PRICE_CHANGE));
    }
}
