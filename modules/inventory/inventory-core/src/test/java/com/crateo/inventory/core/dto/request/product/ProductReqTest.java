package com.crateo.inventory.core.dto.request.product;

import static com.crateo.inventory.core.InventoryTestFixtures.BARCODE;
import static com.crateo.inventory.core.InventoryTestFixtures.BASE_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.BASE_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.COST_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_QTY;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.PRODUCT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.REORDER_POINT;
import static com.crateo.inventory.core.InventoryTestFixtures.SKU;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_BARCODE_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_PACK_UNITS;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_PRODUCT_NAME_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_SKU_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_UNIT_NAME_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_PACK_QTY;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.tax.VatClass;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPageRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

/**
 * Tests the Jakarta constraints on {@code ProductReq}, its unit bodies and {@code ProductUpdateReq}, which turn a bad
 * body into a {@code 400}, and the filters {@code ProductPageReq} binds.
 */
class ProductReqTest {

    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATOR_FACTORY.getValidator();
    private static final String CHARACTER = "a";
    private static final String TOO_LONG_SKU = CHARACTER.repeat(MAX_SKU_LENGTH + 1);
    private static final String TOO_LONG_NAME = CHARACTER.repeat(MAX_PRODUCT_NAME_LENGTH + 1);
    private static final String TOO_LONG_BARCODE = CHARACTER.repeat(MAX_BARCODE_LENGTH + 1);
    private static final String TOO_LONG_UNIT_NAME = CHARACTER.repeat(MAX_UNIT_NAME_LENGTH + 1);
    private static final Long NEGATIVE = -1L;
    private static final Long BELOW_PACK_QTY = MIN_PACK_QTY - 1;
    private static final VatClass VAT_CLASS = VatClass.STANDARD;
    private static final int TWO_VIOLATIONS = 2;
    private static final BaseUnitReq BASE_UNIT = new BaseUnitReq(BASE_UNIT_NAME, BASE_SELL_PRICE);
    private static final PackUnitReq PACK_UNIT = new PackUnitReq(PACK_UNIT_NAME, PACK_QTY, PACK_SELL_PRICE);

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void closeFactory() {
        VALIDATOR_FACTORY.close();
    }

    /**
     * Verifies a create body passes with every field, and with only the SKU, name, VAT class and base unit.
     */
    @Test
    void createBodyPassesWithOrWithoutOptionalFields() {
        UUID categoryId = Ids.newId();

        assertThat(VALIDATOR.validate(new ProductReq(SKU, PRODUCT_NAME, categoryId, BARCODE, VAT_CLASS, REORDER_POINT,
                COST_PRICE, BASE_UNIT, List.of(PACK_UNIT)))).isEmpty();
        assertThat(VALIDATOR.validate(new ProductReq(SKU, PRODUCT_NAME, null, null, VAT_CLASS, null, null,
                new BaseUnitReq(BASE_UNIT_NAME, null), null))).isEmpty();
    }

    /**
     * Verifies a create body is refused with a blank or too long SKU or name, a too long barcode, no VAT class, a
     * negative reorder point or cost, no base unit, or too many pack units.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void createBodyRefusesInvalidFields() {
        List<PackUnitReq> tooMany = Collections.nCopies(MAX_PACK_UNITS + 1, PACK_UNIT);

        assertRefused(new ProductReq(BLANK, PRODUCT_NAME, null, null, VAT_CLASS, null, null, BASE_UNIT, null));
        assertRefused(new ProductReq(TOO_LONG_SKU, PRODUCT_NAME, null, null, VAT_CLASS, null, null, BASE_UNIT, null));
        assertRefused(new ProductReq(SKU, BLANK, null, null, VAT_CLASS, null, null, BASE_UNIT, null));
        assertRefused(new ProductReq(SKU, TOO_LONG_NAME, null, null, VAT_CLASS, null, null, BASE_UNIT, null));
        assertRefused(new ProductReq(SKU, PRODUCT_NAME, null, TOO_LONG_BARCODE, VAT_CLASS, null, null, BASE_UNIT,
                null));
        assertRefused(new ProductReq(SKU, PRODUCT_NAME, null, null, null, null, null, BASE_UNIT, null));
        assertRefused(new ProductReq(SKU, PRODUCT_NAME, null, null, VAT_CLASS, NEGATIVE, null, BASE_UNIT, null));
        assertRefused(new ProductReq(SKU, PRODUCT_NAME, null, null, VAT_CLASS, null, NEGATIVE, BASE_UNIT, null));
        assertRefused(new ProductReq(SKU, PRODUCT_NAME, null, null, VAT_CLASS, null, null, null, null));
        assertRefused(new ProductReq(SKU, PRODUCT_NAME, null, null, VAT_CLASS, null, null, BASE_UNIT, tooMany));
    }

    /**
     * Verifies the unit bodies are checked through the create body: a blank or too long name, a negative price, a
     * missing or too small pack quantity, or a {@code null} pack is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void unitBodiesAreChecked() {
        assertRefused(withBase(new BaseUnitReq(BLANK, null)));
        assertRefused(withBase(new BaseUnitReq(TOO_LONG_UNIT_NAME, null)));
        assertRefused(withBase(new BaseUnitReq(BASE_UNIT_NAME, NEGATIVE)));
        assertRefused(withPacks(List.of(new PackUnitReq(BLANK, PACK_QTY, null))));
        assertRefused(withPacks(List.of(new PackUnitReq(PACK_UNIT_NAME, null, null))));
        assertRefused(withPacks(List.of(new PackUnitReq(PACK_UNIT_NAME, BELOW_PACK_QTY, null))));
        assertRefused(withPacks(List.of(new PackUnitReq(PACK_UNIT_NAME, PACK_QTY, NEGATIVE))));
        assertRefused(withPacks(Collections.singletonList(null)));
    }

    /**
     * Verifies an update body passes with its required fields and no cost, and is refused when the version or
     * reorder point is missing or negative, or the cost is negative.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void updateBodyNeedsVersionAndReorderPoint() {
        assertThat(VALIDATOR.validate(update(VERSION, REORDER_POINT, null))).isEmpty();
        assertRefused(update(null, REORDER_POINT, null));
        assertRefused(update(NEGATIVE, REORDER_POINT, null));
        assertRefused(update(VERSION, null, null));
        assertRefused(update(VERSION, NEGATIVE, null));
        assertRefused(update(VERSION, REORDER_POINT, NEGATIVE));
        assertRefused(new ProductUpdateReq(VERSION, BLANK, PRODUCT_NAME, null, null, VAT_CLASS, REORDER_POINT, null));
    }

    /**
     * Verifies the list query starts without filters on the first page, keeps the filters it is given, and refuses
     * a too long SKU or barcode.
     */
    @Test
    void pageQueryBindsItsFilters() {
        UUID categoryId = Ids.newId();
        ProductPageReq query = new ProductPageReq();
        assertThat(query.getActive()).isNull();
        assertThat(query.getCategoryId()).isNull();
        assertThat(query.getSku()).isNull();
        assertThat(query.getBarcode()).isNull();
        assertThat(query.pageRequest()).isEqualTo(CursorPageRequest.first());

        query.setActive(true);
        query.setCategoryId(categoryId);
        query.setSku(SKU);
        query.setBarcode(BARCODE);

        assertThat(VALIDATOR.validate(query)).isEmpty();
        assertThat(query.getActive()).isTrue();
        assertThat(query.getCategoryId()).isEqualTo(categoryId);
        assertThat(query.getSku()).isEqualTo(SKU);
        assertThat(query.getBarcode()).isEqualTo(BARCODE);
        query.setSku(TOO_LONG_SKU);
        query.setBarcode(TOO_LONG_BARCODE);
        assertThat(VALIDATOR.validate(query)).hasSize(TWO_VIOLATIONS);
    }

    /**
     * Asserts {@code body} breaks at least one constraint.
     *
     * @param body the body
     */
    private static void assertRefused(Object body) {
        assertThat(VALIDATOR.validate(body)).isNotEmpty();
    }

    /**
     * Builds a minimal create body with {@code baseUnit}.
     *
     * @param baseUnit the base unit body
     * @return the body
     */
    private static ProductReq withBase(BaseUnitReq baseUnit) {
        return new ProductReq(SKU, PRODUCT_NAME, null, null, VAT_CLASS, null, null, baseUnit, null);
    }

    /**
     * Builds a minimal create body with {@code packUnits}.
     *
     * @param packUnits the pack unit bodies
     * @return the body
     */
    private static ProductReq withPacks(List<PackUnitReq> packUnits) {
        return new ProductReq(SKU, PRODUCT_NAME, null, null, VAT_CLASS, null, null, BASE_UNIT, packUnits);
    }

    /**
     * Builds an update body with the fixture details.
     *
     * @param version      the version, or {@code null}
     * @param reorderPoint the reorder point, or {@code null}
     * @param costPrice    the cost, or {@code null}
     * @return the body
     */
    private static ProductUpdateReq update(Long version, Long reorderPoint, Long costPrice) {
        return new ProductUpdateReq(version, SKU, PRODUCT_NAME, null, BARCODE, VAT_CLASS, reorderPoint, costPrice);
    }
}
