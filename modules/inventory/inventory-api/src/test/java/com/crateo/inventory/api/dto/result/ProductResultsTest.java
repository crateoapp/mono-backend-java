package com.crateo.inventory.api.dto.result;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_BASE_QTY;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCTS;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_SKU;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_UNITS;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_VAT_CLASS;
import static com.crateo.inventory.api.InventoryApiConstants.MIN_BASE_QTY;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tax.VatClass;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the product lookup results: {@code UnitSummary}, {@code ProductSummary} and
 * {@code FindProductsResult} keep their values, copy their lists, and refuse missing or invalid components.
 */
class ProductResultsTest {

    private static final UUID PRODUCT_ID = Ids.newId();
    private static final UUID UNIT_ID = Ids.newId();
    private static final String NAME = "Carton";
    private static final String SKU = "SKU-1";
    private static final long BASE_QTY = 24L;

    /**
     * Verifies a unit keeps its values, and a base quantity of exactly {@code MIN_BASE_QTY} is accepted.
     */
    @Test
    void unitKeepsItsValues() {
        UnitSummary unit = new UnitSummary(UNIT_ID, NAME, BASE_QTY, true);

        assertThat(unit.unitId()).isEqualTo(UNIT_ID);
        assertThat(unit.name()).isEqualTo(NAME);
        assertThat(unit.baseQty()).isEqualTo(BASE_QTY);
        assertThat(unit.active()).isTrue();
        assertThat(new UnitSummary(UNIT_ID, NAME, MIN_BASE_QTY, false).baseQty()).isEqualTo(MIN_BASE_QTY);
    }

    /**
     * Verifies a unit rejects a {@code null} ID, a blank name and a base quantity below {@code MIN_BASE_QTY}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void unitRejectsBadValues() {
        assertFails(() -> new UnitSummary(null, NAME, BASE_QTY, true), String.format(MSG_REQUIRED, FIELD_UNIT_ID));
        assertFails(() -> new UnitSummary(UNIT_ID, " ", BASE_QTY, true), String.format(MSG_BLANK, FIELD_NAME));
        assertFails(() -> new UnitSummary(UNIT_ID, NAME, MIN_BASE_QTY - 1, true),
                String.format(MSG_AT_LEAST, FIELD_BASE_QTY, MIN_BASE_QTY, MIN_BASE_QTY - 1));
    }

    /**
     * Verifies a product keeps its values and an unmodifiable copy of its units.
     */
    @Test
    void productKeepsItsValuesAndCopiesTheUnits() {
        List<UnitSummary> units = new ArrayList<>(List.of(new UnitSummary(UNIT_ID, NAME, BASE_QTY, true)));

        ProductSummary product = new ProductSummary(PRODUCT_ID, SKU, NAME, VatClass.EXEMPT, true, units);
        units.clear();

        assertThat(product.productId()).isEqualTo(PRODUCT_ID);
        assertThat(product.sku()).isEqualTo(SKU);
        assertThat(product.name()).isEqualTo(NAME);
        assertThat(product.vatClass()).isEqualTo(VatClass.EXEMPT);
        assertThat(product.active()).isTrue();
        assertThat(product.units()).hasSize(1);
        assertThatThrownBy(() -> product.units().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    /**
     * Verifies a product rejects a {@code null} ID, VAT class or unit list, and a blank SKU or name.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void productRejectsBadValues() {
        assertFails(() -> new ProductSummary(null, SKU, NAME, VatClass.STANDARD, true, List.of()),
                String.format(MSG_REQUIRED, FIELD_PRODUCT_ID));
        assertFails(() -> new ProductSummary(PRODUCT_ID, " ", NAME, VatClass.STANDARD, true, List.of()),
                String.format(MSG_BLANK, FIELD_SKU));
        assertFails(() -> new ProductSummary(PRODUCT_ID, SKU, " ", VatClass.STANDARD, true, List.of()),
                String.format(MSG_BLANK, FIELD_NAME));
        assertFails(() -> new ProductSummary(PRODUCT_ID, SKU, NAME, null, true, List.of()),
                String.format(MSG_REQUIRED, FIELD_VAT_CLASS));
        assertFails(() -> new ProductSummary(PRODUCT_ID, SKU, NAME, VatClass.STANDARD, true, null),
                String.format(MSG_REQUIRED, FIELD_UNITS));
    }

    /**
     * Verifies a result keeps an unmodifiable copy of its products, and rejects a {@code null} list.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void resultCopiesTheProducts() {
        List<ProductSummary> products = new ArrayList<>(List.of(
                new ProductSummary(PRODUCT_ID, SKU, NAME, VatClass.STANDARD, true, List.of())));

        FindProductsResult result = new FindProductsResult(products);
        products.clear();

        assertThat(result.products()).hasSize(1);
        assertThatThrownBy(() -> result.products().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertFails(() -> new FindProductsResult(null), String.format(MSG_REQUIRED, FIELD_PRODUCTS));
    }

    /**
     * Asserts {@code call} fails validation with {@code detail}.
     *
     * @param call   the call
     * @param detail the expected message
     */
    private static void assertFails(ThrowingCallable call, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
