package com.crateo.order.core.model;

import static com.crateo.order.core.OrderTestFixtures.PRODUCT_NAME;
import static com.crateo.order.core.OrderTestFixtures.SKU;
import static com.crateo.order.core.OrderTestFixtures.UNIT_BASE_QTY;
import static com.crateo.order.core.OrderTestFixtures.UNIT_NAME;
import static com.crateo.order.core.OrderTestFixtures.assertValidationFailure;
import static com.crateo.order.core.OrderTestFixtures.lineInput;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_LINE;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_PRODUCT_NAME;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_SKU;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_UNIT_BASE_QTY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_UNIT_NAME;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_VAT_CLASS;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_PRODUCT_NAME_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_SKU_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_UNIT_NAME_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_UNIT_BASE_QTY;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.tax.VatClass;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ResolvedLine}: what it keeps and the values it refuses.
 */
class ResolvedLineTest {

    private static final String FILLER = "a";
    private final PurchaseOrderLineInput input = lineInput();

    /**
     * Verifies the record keeps its values, and accepts names of exactly the longest allowed length.
     */
    @Test
    void keepsItsValues() {
        ResolvedLine line = new ResolvedLine(input, SKU, PRODUCT_NAME, UNIT_NAME, UNIT_BASE_QTY, VatClass.EXEMPT);

        assertThat(line.line()).isEqualTo(input);
        assertThat(line.sku()).isEqualTo(SKU);
        assertThat(line.productName()).isEqualTo(PRODUCT_NAME);
        assertThat(line.unitName()).isEqualTo(UNIT_NAME);
        assertThat(line.unitBaseQty()).isEqualTo(UNIT_BASE_QTY);
        assertThat(line.vatClass()).isEqualTo(VatClass.EXEMPT);
        assertThat(new ResolvedLine(input, StringUtils.repeat(FILLER, MAX_SKU_LENGTH),
                StringUtils.repeat(FILLER, MAX_PRODUCT_NAME_LENGTH), StringUtils.repeat(FILLER, MAX_UNIT_NAME_LENGTH),
                MIN_UNIT_BASE_QTY, VatClass.STANDARD)).isNotNull();
    }

    /**
     * Verifies a {@code null} line or VAT class is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertValidationFailure(() -> new ResolvedLine(null, SKU, PRODUCT_NAME, UNIT_NAME, UNIT_BASE_QTY,
                VatClass.STANDARD), String.format(MSG_REQUIRED, FIELD_LINE));
        assertValidationFailure(() -> new ResolvedLine(input, SKU, PRODUCT_NAME, UNIT_NAME, UNIT_BASE_QTY, null),
                String.format(MSG_REQUIRED, FIELD_VAT_CLASS));
    }

    /**
     * Verifies a blank SKU, product name or unit name is rejected with {@code MSG_BLANK}.
     */
    @Test
    void rejectsBlankNames() {
        assertValidationFailure(() -> new ResolvedLine(input, " ", PRODUCT_NAME, UNIT_NAME, UNIT_BASE_QTY,
                VatClass.STANDARD), String.format(MSG_BLANK, FIELD_SKU));
        assertValidationFailure(() -> new ResolvedLine(input, SKU, " ", UNIT_NAME, UNIT_BASE_QTY, VatClass.STANDARD),
                String.format(MSG_BLANK, FIELD_PRODUCT_NAME));
        assertValidationFailure(() -> new ResolvedLine(input, SKU, PRODUCT_NAME, " ", UNIT_BASE_QTY,
                VatClass.STANDARD), String.format(MSG_BLANK, FIELD_UNIT_NAME));
    }

    /**
     * Verifies a SKU, product name or unit name one character too long is rejected with {@code MSG_MAX_LENGTH}.
     */
    @Test
    void rejectsTooLongNames() {
        assertValidationFailure(() -> new ResolvedLine(input, StringUtils.repeat(FILLER, MAX_SKU_LENGTH + 1),
                PRODUCT_NAME, UNIT_NAME, UNIT_BASE_QTY, VatClass.STANDARD),
                String.format(MSG_MAX_LENGTH, FIELD_SKU, MAX_SKU_LENGTH, MAX_SKU_LENGTH + 1));
        assertValidationFailure(() -> new ResolvedLine(input, SKU,
                StringUtils.repeat(FILLER, MAX_PRODUCT_NAME_LENGTH + 1), UNIT_NAME, UNIT_BASE_QTY, VatClass.STANDARD),
                String.format(MSG_MAX_LENGTH, FIELD_PRODUCT_NAME, MAX_PRODUCT_NAME_LENGTH,
                        MAX_PRODUCT_NAME_LENGTH + 1));
        assertValidationFailure(() -> new ResolvedLine(input, SKU, PRODUCT_NAME,
                StringUtils.repeat(FILLER, MAX_UNIT_NAME_LENGTH + 1), UNIT_BASE_QTY, VatClass.STANDARD),
                String.format(MSG_MAX_LENGTH, FIELD_UNIT_NAME, MAX_UNIT_NAME_LENGTH, MAX_UNIT_NAME_LENGTH + 1));
    }

    /**
     * Verifies a base quantity below {@code MIN_UNIT_BASE_QTY} is rejected with {@code MSG_AT_LEAST}.
     */
    @Test
    void rejectsABaseQuantityBelowOne() {
        long below = MIN_UNIT_BASE_QTY - 1;
        assertValidationFailure(() -> new ResolvedLine(input, SKU, PRODUCT_NAME, UNIT_NAME, below,
                VatClass.STANDARD), String.format(MSG_AT_LEAST, FIELD_UNIT_BASE_QTY, MIN_UNIT_BASE_QTY, below));
    }
}
