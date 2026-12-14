package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.InventoryTestFixtures.BASE_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.COST_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_QTY;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.InventoryTestFixtures.baseUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.packUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.productDetails;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_BASE_UNIT_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PACK_QTY_REPEATED;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_UNIT_NAME_REPEATED;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_BASE_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_BASE_UNIT;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_COST_PRICE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_DETAILS;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PACK_UNITS;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_PACK_UNITS;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_PACK_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_PACK_UNITS;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.id.Ids;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code NewProduct}: a product with only its base unit, the copy of the pack units, and the
 * arguments and unit combinations its constructor refuses.
 */
class NewProductTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID CREATED_BY = Ids.newId();
    private static final long NEGATIVE_AMOUNT = -1L;
    private static final long BELOW_PACK_QTY = MIN_PACK_QTY - 1;
    private static final long BASE_QTY_OF_TWO = 2L;
    private static final long OTHER_PACK_QTY = 12L;
    private static final String PACK_NAME_OTHER_FORM = "  crâte ";
    private static final String BASE_NAME_OTHER_CASE = "BOTTLE";
    private static final String OTHER_PACK_NAME = "Pack";

    /**
     * Verifies a product may have only its base unit and no cost.
     */
    @Test
    void acceptsOnlyTheBaseUnit() {
        NewProduct newProduct = newProduct(baseUnit(), List.of());

        assertThat(newProduct.packUnits()).isEmpty();
        assertThat(newProduct.costPrice()).isNull();
    }

    /**
     * Verifies the pack units are copied, so a later change to the caller's list doesn't reach the product.
     */
    @Test
    void copiesThePackUnits() {
        List<NewUnit> packUnits = new ArrayList<>(List.of(packUnit()));
        NewProduct newProduct = newProduct(baseUnit(), packUnits);

        packUnits.clear();

        assertThat(newProduct.packUnits()).containsExactly(packUnit());
        assertThat(catchThrowable(() -> newProduct.packUnits().clear()))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    /**
     * Verifies a {@code null} business, creator, details, base unit or pack list, or a negative cost, is rejected
     * naming the field.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        ProductDetails details = productDetails();
        NewUnit baseUnit = baseUnit();
        List<NewUnit> packUnits = List.of();

        assertValidationFailure(() -> new NewProduct(null, CREATED_BY, details, null, baseUnit, packUnits),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new NewProduct(BUSINESS_ID, null, details, null, baseUnit, packUnits),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new NewProduct(BUSINESS_ID, CREATED_BY, null, null, baseUnit, packUnits),
                String.format(MSG_REQUIRED, FIELD_DETAILS));
        assertValidationFailure(() -> new NewProduct(BUSINESS_ID, CREATED_BY, details, NEGATIVE_AMOUNT, baseUnit,
                packUnits), String.format(MSG_AT_LEAST, FIELD_COST_PRICE, MIN_AMOUNT, NEGATIVE_AMOUNT));
        assertValidationFailure(() -> new NewProduct(BUSINESS_ID, CREATED_BY, details, COST_PRICE, null, packUnits),
                String.format(MSG_REQUIRED, FIELD_BASE_UNIT));
        assertValidationFailure(() -> new NewProduct(BUSINESS_ID, CREATED_BY, details, COST_PRICE, baseUnit, null),
                String.format(MSG_REQUIRED, FIELD_PACK_UNITS));
    }

    /**
     * Verifies {@code MAX_PACK_UNITS} pack units are accepted and one more is rejected.
     */
    @Test
    void enforcesMaximumPackUnits() {
        List<NewUnit> most = packUnits(MAX_PACK_UNITS);
        List<NewUnit> tooMany = packUnits(MAX_PACK_UNITS + 1);

        assertThat(newProduct(baseUnit(), most).packUnits()).hasSize(MAX_PACK_UNITS);
        assertValidationFailure(() -> newProduct(baseUnit(), tooMany),
                String.format(MSG_BETWEEN, FIELD_PACK_UNITS, MIN_PACK_UNITS, MAX_PACK_UNITS, tooMany.size()));
    }

    /**
     * Verifies a base unit holding more than one base unit is rejected with {@code DETAIL_BASE_UNIT_QTY}.
     */
    @Test
    void rejectsABaseUnitOfMoreThanOne() {
        NewUnit baseUnit = new NewUnit(BASE_UNIT_NAME, BASE_QTY_OF_TWO, null);

        assertValidationFailure(() -> newProduct(baseUnit, List.of()),
                String.format(DETAIL_BASE_UNIT_QTY, BASE_QTY_OF_TWO));
    }

    /**
     * Verifies a pack unit holding fewer than {@code MIN_PACK_QTY} base units is rejected.
     */
    @Test
    void rejectsAPackBelowTheMinimum() {
        NewUnit packUnit = new NewUnit(PACK_UNIT_NAME, BELOW_PACK_QTY, null);

        assertValidationFailure(() -> newProduct(baseUnit(), List.of(packUnit)),
                String.format(MSG_AT_LEAST, FIELD_BASE_QTY, MIN_PACK_QTY, BELOW_PACK_QTY));
    }

    /**
     * Verifies two units whose names differ only in case, accents or spaces are rejected with
     * {@code DETAIL_UNIT_NAME_REPEATED}, whether the clash is with the base unit or another pack.
     */
    @Test
    void rejectsARepeatedUnitName() {
        NewUnit sameAsPack = new NewUnit(PACK_NAME_OTHER_FORM, OTHER_PACK_QTY, null);
        NewUnit sameAsBase = new NewUnit(BASE_NAME_OTHER_CASE, PACK_QTY, null);

        assertValidationFailure(() -> newProduct(baseUnit(), List.of(packUnit(), sameAsPack)),
                String.format(DETAIL_UNIT_NAME_REPEATED, PACK_NAME_OTHER_FORM));
        assertValidationFailure(() -> newProduct(baseUnit(), List.of(sameAsBase)),
                String.format(DETAIL_UNIT_NAME_REPEATED, BASE_NAME_OTHER_CASE));
    }

    /**
     * Verifies two pack units holding the same quantity are rejected with {@code DETAIL_PACK_QTY_REPEATED}.
     */
    @Test
    void rejectsARepeatedPackQuantity() {
        NewUnit sameQuantity = new NewUnit(OTHER_PACK_NAME, PACK_QTY, PACK_SELL_PRICE);

        assertValidationFailure(() -> newProduct(baseUnit(), List.of(packUnit(), sameQuantity)),
                String.format(DETAIL_PACK_QTY_REPEATED, PACK_QTY));
    }

    /**
     * Builds a product without a cost, with {@code productDetails()}.
     *
     * @param baseUnit  the base unit
     * @param packUnits the pack units
     * @return the product
     */
    private static NewProduct newProduct(NewUnit baseUnit, List<NewUnit> packUnits) {
        return new NewProduct(BUSINESS_ID, CREATED_BY, productDetails(), null, baseUnit, packUnits);
    }

    /**
     * Builds {@code count} pack units with distinct names and quantities, from {@code MIN_PACK_QTY} up.
     *
     * @param count how many
     * @return the pack units
     */
    private static List<NewUnit> packUnits(int count) {
        return LongStream.range(MIN_PACK_QTY, MIN_PACK_QTY + count)
                .mapToObj(quantity -> new NewUnit(PACK_UNIT_NAME + quantity, quantity, null))
                .toList();
    }
}
