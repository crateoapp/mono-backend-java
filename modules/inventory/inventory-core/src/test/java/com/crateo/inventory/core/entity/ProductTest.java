package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.InventoryTestFixtures.BARCODE;
import static com.crateo.inventory.core.InventoryTestFixtures.BASE_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.BASE_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.COST_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.PRODUCT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.REORDER_POINT;
import static com.crateo.inventory.core.InventoryTestFixtures.SKU;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.InventoryTestFixtures.baseUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.packUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.productDetails;
import static com.crateo.inventory.core.constant.product.ProductConstants.BASE_UNIT_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.COST_SCALE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_AVG_COST;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_COST_PRICE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_DETAILS;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.money.MoneyConstants.DEFAULT_CURRENCY;
import static com.crateo.platform.contracts.money.MoneyConstants.FIELD_CURRENCY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.tax.VatClass;
import com.crateo.inventory.core.model.product.NewUnit;
import com.crateo.inventory.core.model.product.ProductDetails;
import com.crateo.platform.contracts.id.Ids;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the {@code Product} entity: what the constructor stores, adding units, the change methods, and the
 * arguments they refuse.
 */
class ProductTest {

    private static final UUID ID = Ids.newId();
    private static final UUID CREATED_BY = Ids.newId();
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final UUID CATEGORY_ID = Ids.newId();
    private static final String NEW_SKU = "FANTA-50CL";
    private static final String NEW_NAME = "Fanta 50cl";
    private static final long NEW_REORDER_POINT = 12L;
    private static final long NEW_COST_PRICE = 27_500L;
    private static final long NEGATIVE_AMOUNT = -1L;
    /** Ends in a tie at the fifth decimal place, which banker's rounding sends to the even fourth. */
    private static final BigDecimal AVG_COST_TIE = new BigDecimal("1000.00025");
    private static final BigDecimal ROUNDED_AVG_COST = new BigDecimal("1000.0002");
    private static final BigDecimal NEGATIVE_AVG_COST = new BigDecimal("-0.0001");
    private static final long NEW_VERSION = 0L;
    private static final int TWO_UNITS = 2;
    private static final Instant LATER = NOW.plusSeconds(60);
    private static final String OTHER_PACK_NAME = "Pack";
    private static final long OTHER_PACK_QTY = 6L;
    private static final long ONE_UNIT = 1L;

    /**
     * Verifies a new product holds its details, currency and cost at {@code COST_SCALE}, starts active without units,
     * and has both timestamps at creation time.
     */
    @Test
    void storesWhatItIsGiven() {
        Product product = product(COST_PRICE);

        assertThat(product.getId()).isEqualTo(ID);
        assertThat(product.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(product.getSku()).isEqualTo(SKU);
        assertThat(product.getName()).isEqualTo(PRODUCT_NAME);
        assertThat(product.getCategoryId()).isNull();
        assertThat(product.getBarcode()).isEqualTo(BARCODE);
        assertThat(product.getVatClass()).isEqualTo(VatClass.STANDARD);
        assertThat(product.getReorderPoint()).isEqualTo(REORDER_POINT);
        assertThat(product.getCurrency()).isEqualTo(DEFAULT_CURRENCY.getCurrencyCode());
        assertThat(product.getAvgCost()).isEqualTo(BigDecimal.valueOf(COST_PRICE).setScale(COST_SCALE));
        assertThat(product.isActive()).isTrue();
        assertThat(product.getUnits()).isEmpty();
        assertThat(product.getCreatedBy()).isEqualTo(CREATED_BY);
        assertThat(product.getCreatedAt()).isEqualTo(NOW);
        assertThat(product.getUpdatedAt()).isEqualTo(NOW);
        assertThat(product.getUpdatedBy()).isNull();
        assertThat(product.getVersion()).isEqualTo(NEW_VERSION);
        assertThat(product.isNew()).isTrue();
    }

    /**
     * Verifies a {@code null} ID, time, creator, business, currency or details, or a negative cost, is rejected
     * naming the argument.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        ProductDetails details = productDetails();
        assertValidationFailure(() -> new Product(null, NOW, CREATED_BY, BUSINESS_ID, DEFAULT_CURRENCY, details,
                COST_PRICE), String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new Product(ID, null, CREATED_BY, BUSINESS_ID, DEFAULT_CURRENCY, details,
                COST_PRICE), String.format(MSG_REQUIRED, FIELD_NOW));
        assertValidationFailure(() -> new Product(ID, NOW, null, BUSINESS_ID, DEFAULT_CURRENCY, details,
                COST_PRICE), String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new Product(ID, NOW, CREATED_BY, null, DEFAULT_CURRENCY, details,
                COST_PRICE), String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new Product(ID, NOW, CREATED_BY, BUSINESS_ID, null, details, COST_PRICE),
                String.format(MSG_REQUIRED, FIELD_CURRENCY));
        assertValidationFailure(() -> new Product(ID, NOW, CREATED_BY, BUSINESS_ID, DEFAULT_CURRENCY, null,
                COST_PRICE), String.format(MSG_REQUIRED, FIELD_DETAILS));
        assertValidationFailure(() -> product(NEGATIVE_AMOUNT),
                String.format(MSG_AT_LEAST, FIELD_COST_PRICE, MIN_AMOUNT, NEGATIVE_AMOUNT));
    }

    /**
     * Verifies {@code addUnit} adds active units of the product's business in order, and {@code getUnits} can't be
     * changed by a caller.
     */
    @Test
    void addUnitKeepsTheUnits() {
        Product product = product(COST_PRICE);
        UUID unitId = Ids.newId();

        product.addUnit(unitId, baseUnit());
        product.addUnit(Ids.newId(), packUnit());

        ProductUnit unit = product.getUnits().getFirst();
        assertThat(product.getUnits()).hasSize(TWO_UNITS);
        assertThat(unit.getId()).isEqualTo(unitId);
        assertThat(unit.getName()).isEqualTo(BASE_UNIT_NAME);
        assertThat(unit.getBaseQty()).isEqualTo(BASE_UNIT_QTY);
        assertThat(unit.getSellPrice()).isEqualTo(BASE_SELL_PRICE);
        assertThat(unit.isActive()).isTrue();
        assertThat(catchThrowable(() -> product.getUnits().clear()))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    /**
     * Verifies {@code changeDetails} stores every detail, the user and the time, and keeps the cost.
     */
    @Test
    void changeDetailsStoresTheChange() {
        Product product = product(COST_PRICE);
        ProductDetails details = new ProductDetails(NEW_SKU, NEW_NAME, CATEGORY_ID, null, VatClass.EXEMPT,
                NEW_REORDER_POINT);

        product.changeDetails(details, UPDATED_BY, LATER);

        assertThat(product.getSku()).isEqualTo(NEW_SKU);
        assertThat(product.getName()).isEqualTo(NEW_NAME);
        assertThat(product.getCategoryId()).isEqualTo(CATEGORY_ID);
        assertThat(product.getBarcode()).isNull();
        assertThat(product.getVatClass()).isEqualTo(VatClass.EXEMPT);
        assertThat(product.getReorderPoint()).isEqualTo(NEW_REORDER_POINT);
        assertThat(product.getUpdatedBy()).isEqualTo(UPDATED_BY);
        assertThat(product.getUpdatedAt()).isEqualTo(LATER);
        assertThat(product.getAvgCost()).isEqualTo(BigDecimal.valueOf(COST_PRICE).setScale(COST_SCALE));
    }

    /**
     * Verifies {@code changeDetails} refuses {@code null} details, user or time and keeps the details.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void changeDetailsRejectsNullArguments() {
        Product product = product(COST_PRICE);
        ProductDetails details = productDetails();

        assertValidationFailure(() -> product.changeDetails(null, UPDATED_BY, LATER),
                String.format(MSG_REQUIRED, FIELD_DETAILS));
        assertValidationFailure(() -> product.changeDetails(details, null, LATER),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> product.changeDetails(details, UPDATED_BY, null),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertThat(product.getUpdatedBy()).isNull();
    }

    /**
     * Verifies {@code changeCost} stores the new cost at {@code COST_SCALE}, the user and the time, and refuses a
     * negative cost.
     */
    @Test
    void changeCostStoresTheCost() {
        Product product = product(COST_PRICE);

        product.changeCost(NEW_COST_PRICE, UPDATED_BY, LATER);

        assertThat(product.getAvgCost()).isEqualTo(BigDecimal.valueOf(NEW_COST_PRICE).setScale(COST_SCALE));
        assertThat(product.getUpdatedBy()).isEqualTo(UPDATED_BY);
        assertThat(product.getUpdatedAt()).isEqualTo(LATER);
        assertValidationFailure(() -> product.changeCost(NEGATIVE_AMOUNT, UPDATED_BY, LATER),
                String.format(MSG_AT_LEAST, FIELD_COST_PRICE, MIN_AMOUNT, NEGATIVE_AMOUNT));
    }

    /**
     * Verifies {@code changeAverageCost} stores the average at {@code COST_SCALE} with banker's rounding, with the
     * user and the time, and refuses a missing or negative average.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void changeAverageCostRoundsHalfToEven() {
        Product product = product(COST_PRICE);

        product.changeAverageCost(AVG_COST_TIE, UPDATED_BY, LATER);

        assertThat(product.getAvgCost()).isEqualTo(ROUNDED_AVG_COST);
        assertThat(product.getUpdatedBy()).isEqualTo(UPDATED_BY);
        assertThat(product.getUpdatedAt()).isEqualTo(LATER);
        assertValidationFailure(() -> product.changeAverageCost(null, UPDATED_BY, LATER),
                String.format(MSG_REQUIRED, FIELD_AVG_COST));
        assertValidationFailure(() -> product.changeAverageCost(NEGATIVE_AVG_COST, UPDATED_BY, LATER),
                String.format(MSG_AT_LEAST, FIELD_AVG_COST, MIN_AMOUNT, -1));
        assertThat(product.getAvgCost()).isEqualTo(ROUNDED_AVG_COST);
    }

    /**
     * Verifies {@code changeActive} deactivates and reactivates, recording the user and the time, and refuses a
     * {@code null} user.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void changeActiveStoresTheState() {
        Product product = product(COST_PRICE);

        product.changeActive(false, UPDATED_BY, LATER);
        boolean afterDeactivation = product.isActive();
        product.changeActive(true, UPDATED_BY, LATER);

        assertThat(afterDeactivation).isFalse();
        assertThat(product.isActive()).isTrue();
        assertThat(product.getUpdatedBy()).isEqualTo(UPDATED_BY);
        assertValidationFailure(() -> product.changeActive(false, null, LATER),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertThat(product.isActive()).isTrue();
    }

    /**
     * Verifies {@code findUnit} finds a unit by ID, gives nothing for another ID, and refuses a {@code null} one.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void findUnitFindsByItsId() {
        Product product = product(COST_PRICE);
        UUID unitId = Ids.newId();
        product.addUnit(unitId, packUnit());

        assertThat(product.findUnit(unitId)).hasValueSatisfying(unit ->
                assertThat(unit.getName()).isEqualTo(PACK_UNIT_NAME));
        assertThat(product.findUnit(Ids.newId())).isEmpty();
        assertValidationFailure(() -> product.findUnit(null), String.format(MSG_REQUIRED, FIELD_UNIT_ID));
    }

    /**
     * Verifies {@code activePackUnits} counts only the active pack units, never the base unit.
     */
    @Test
    void activePackUnitsLeavesOutBaseAndInactiveUnits() {
        Product product = product(COST_PRICE);
        UUID inactiveId = Ids.newId();
        product.addUnit(Ids.newId(), baseUnit());
        product.addUnit(Ids.newId(), packUnit());
        product.addUnit(inactiveId, new NewUnit(OTHER_PACK_NAME, OTHER_PACK_QTY, null));
        product.findUnit(inactiveId).orElseThrow().changeActive(false);

        assertThat(product.activePackUnits()).isEqualTo(ONE_UNIT);
    }

    /**
     * Verifies {@code touch} records the user and the time, and refuses a {@code null} user or time.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void touchRecordsTheChange() {
        Product product = product(COST_PRICE);

        product.touch(UPDATED_BY, LATER);

        assertThat(product.getUpdatedBy()).isEqualTo(UPDATED_BY);
        assertThat(product.getUpdatedAt()).isEqualTo(LATER);
        assertValidationFailure(() -> product.touch(null, LATER), String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> product.touch(UPDATED_BY, null), String.format(MSG_REQUIRED, FIELD_NOW));
    }

    /**
     * Builds a product with {@code productDetails()} costing {@code costPrice}, every other argument valid.
     *
     * @param costPrice the cost per base unit, in kobo
     * @return the product
     */
    private static Product product(long costPrice) {
        return new Product(ID, NOW, CREATED_BY, BUSINESS_ID, DEFAULT_CURRENCY, productDetails(), costPrice);
    }
}
