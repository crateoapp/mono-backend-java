package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.InventoryTestFixtures.BARCODE;
import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.PRODUCT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.REORDER_POINT;
import static com.crateo.inventory.core.InventoryTestFixtures.SKU;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_BARCODE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_REORDER_POINT;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_SKU;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_VAT_CLASS;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_BARCODE_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_PRODUCT_NAME_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_SKU_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.tax.VatClass;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ProductDetails}: the optional fields, the arguments its constructor refuses, and
 * {@code normalized}.
 */
class ProductDetailsTest {

    private static final String CHARACTER = "a";
    private static final VatClass VAT_CLASS = VatClass.STANDARD;
    private static final long NEGATIVE_AMOUNT = -1L;
    private static final String UNNORMALIZED_SKU = "  COKE \t 35CL ";
    private static final String NORMALIZED_SKU = "COKE 35CL";
    private static final String UNNORMALIZED_NAME = " Coca-Cola \n 35cl ";
    private static final String NORMALIZED_NAME = "Coca-Cola 35cl";
    private static final String SPACED_BARCODE = " 5449 0000 00996 ";

    /**
     * Verifies the category and barcode may be left out.
     */
    @Test
    void categoryAndBarcodeAreOptional() {
        ProductDetails details = new ProductDetails(SKU, PRODUCT_NAME, null, null, VAT_CLASS, MIN_AMOUNT);

        assertThat(details.categoryId()).isNull();
        assertThat(details.barcode()).isNull();
    }

    /**
     * Verifies a blank or too long SKU or name, a too long barcode, a {@code null} VAT class or a negative reorder
     * point is rejected naming the field.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        int skuLength = MAX_SKU_LENGTH + 1;
        int nameLength = MAX_PRODUCT_NAME_LENGTH + 1;
        int barcodeLength = MAX_BARCODE_LENGTH + 1;
        String longSku = CHARACTER.repeat(skuLength);
        String longName = CHARACTER.repeat(nameLength);
        String longBarcode = CHARACTER.repeat(barcodeLength);

        assertValidationFailure(() -> details(BLANK, PRODUCT_NAME, BARCODE), String.format(MSG_BLANK, FIELD_SKU));
        assertValidationFailure(() -> details(longSku, PRODUCT_NAME, BARCODE),
                String.format(MSG_MAX_LENGTH, FIELD_SKU, MAX_SKU_LENGTH, skuLength));
        assertValidationFailure(() -> details(SKU, BLANK, BARCODE), String.format(MSG_BLANK, FIELD_NAME));
        assertValidationFailure(() -> details(SKU, longName, BARCODE),
                String.format(MSG_MAX_LENGTH, FIELD_NAME, MAX_PRODUCT_NAME_LENGTH, nameLength));
        assertValidationFailure(() -> details(SKU, PRODUCT_NAME, longBarcode),
                String.format(MSG_MAX_LENGTH, FIELD_BARCODE, MAX_BARCODE_LENGTH, barcodeLength));
        assertValidationFailure(() -> new ProductDetails(SKU, PRODUCT_NAME, null, BARCODE, null, REORDER_POINT),
                String.format(MSG_REQUIRED, FIELD_VAT_CLASS));
        assertValidationFailure(() -> new ProductDetails(SKU, PRODUCT_NAME, null, BARCODE, VAT_CLASS, NEGATIVE_AMOUNT),
                String.format(MSG_AT_LEAST, FIELD_REORDER_POINT, MIN_AMOUNT, NEGATIVE_AMOUNT));
    }

    /**
     * Verifies {@code normalized} collapses the spaces of the SKU and name, removes every space from the barcode,
     * and keeps the other fields.
     */
    @Test
    void normalizedCleansTheText() {
        UUID categoryId = Ids.newId();
        ProductDetails details = new ProductDetails(UNNORMALIZED_SKU, UNNORMALIZED_NAME, categoryId, SPACED_BARCODE,
                VatClass.ZERO_RATED, REORDER_POINT);

        ProductDetails normalized = details.normalized();

        assertThat(normalized).isEqualTo(new ProductDetails(NORMALIZED_SKU, NORMALIZED_NAME, categoryId, BARCODE,
                VatClass.ZERO_RATED, REORDER_POINT));
    }

    /**
     * Verifies {@code normalized} turns a blank barcode into {@code null} and keeps a missing one missing.
     */
    @Test
    void normalizedDropsABlankBarcode() {
        assertThat(details(SKU, PRODUCT_NAME, BLANK).normalized().barcode()).isNull();
        assertThat(details(SKU, PRODUCT_NAME, null).normalized().barcode()).isNull();
    }

    /**
     * Builds standard-rated details in no category with {@code REORDER_POINT}.
     *
     * @param sku     the SKU
     * @param name    the name
     * @param barcode the barcode, or {@code null} for none
     * @return the details
     */
    private static ProductDetails details(String sku, String name, String barcode) {
        return new ProductDetails(sku, name, null, barcode, VAT_CLASS, REORDER_POINT);
    }
}
