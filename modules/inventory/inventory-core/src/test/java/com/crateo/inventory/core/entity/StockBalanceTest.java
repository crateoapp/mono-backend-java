package com.crateo.inventory.core.entity;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.StockTestFixtures.ON_HAND;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_ON_HAND;
import static com.crateo.inventory.core.constant.stock.StockConstants.NO_STOCK;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StockBalance}: a new balance is empty, {@code apply} moves the on-hand and never below zero,
 * and its constructor refuses missing values.
 */
class StockBalanceTest {

    private static final UUID ID = Ids.newId();
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID LOCATION_ID = Ids.newId();
    private static final UUID PRODUCT_ID = Ids.newId();

    /**
     * Verifies a new balance holds nothing, reserves nothing and is at version 0.
     */
    @Test
    void newBalanceIsEmpty() {
        StockBalance balance = new StockBalance(ID, BUSINESS_ID, LOCATION_ID, PRODUCT_ID);

        assertThat(balance.getId()).isEqualTo(ID);
        assertThat(balance.getLocationId()).isEqualTo(LOCATION_ID);
        assertThat(balance.getProductId()).isEqualTo(PRODUCT_ID);
        assertThat(balance.getOnHand()).isZero();
        assertThat(balance.getReserved()).isZero();
        assertThat(balance.getVersion()).isZero();
    }

    /**
     * Verifies {@code apply} adds and removes quantities, down to exactly zero.
     */
    @Test
    void applyMovesTheOnHand() {
        StockBalance balance = new StockBalance(ID, BUSINESS_ID, LOCATION_ID, PRODUCT_ID);

        balance.apply(ON_HAND);
        balance.apply(-QTY);
        long afterRemoval = balance.getOnHand();
        balance.apply(-(ON_HAND - QTY));

        assertThat(afterRemoval).isEqualTo(ON_HAND - QTY);
        assertThat(balance.getOnHand()).isEqualTo(NO_STOCK);
    }

    /**
     * Verifies {@code apply} refuses a change that would go below zero, leaves the on-hand unchanged, and does not
     * wrap around on overflow.
     */
    @Test
    void applyRefusesNegativeStockAndOverflow() {
        StockBalance balance = new StockBalance(ID, BUSINESS_ID, LOCATION_ID, PRODUCT_ID);
        balance.apply(QTY);

        assertValidationFailure(() -> balance.apply(-(QTY + 1)),
                String.format(MSG_AT_LEAST, FIELD_ON_HAND, NO_STOCK, -1));
        assertThat(balance.getOnHand()).isEqualTo(QTY);
        assertThatThrownBy(() -> balance.apply(Long.MAX_VALUE)).isInstanceOf(ArithmeticException.class);
        assertThat(balance.getOnHand()).isEqualTo(QTY);
    }

    /**
     * Verifies a {@code null} ID, business, location or product is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsMissingValues() {
        assertValidationFailure(() -> new StockBalance(null, BUSINESS_ID, LOCATION_ID, PRODUCT_ID),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new StockBalance(ID, null, LOCATION_ID, PRODUCT_ID),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new StockBalance(ID, BUSINESS_ID, null, PRODUCT_ID),
                String.format(MSG_REQUIRED, FIELD_LOCATION_ID));
        assertValidationFailure(() -> new StockBalance(ID, BUSINESS_ID, LOCATION_ID, null),
                String.format(MSG_REQUIRED, FIELD_PRODUCT_ID));
    }
}
