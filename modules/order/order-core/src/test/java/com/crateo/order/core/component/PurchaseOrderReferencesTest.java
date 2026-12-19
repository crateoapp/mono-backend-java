package com.crateo.order.core.component;

import static com.crateo.order.core.OrderTestFixtures.NOTES;
import static com.crateo.order.core.OrderTestFixtures.PRODUCT_NAME;
import static com.crateo.order.core.OrderTestFixtures.QUANTITY;
import static com.crateo.order.core.OrderTestFixtures.SKU;
import static com.crateo.order.core.OrderTestFixtures.SUPPLIER_NAME;
import static com.crateo.order.core.OrderTestFixtures.UNIT_BASE_QTY;
import static com.crateo.order.core.OrderTestFixtures.UNIT_COST_MINOR;
import static com.crateo.order.core.OrderTestFixtures.UNIT_NAME;
import static com.crateo.order.core.OrderTestFixtures.assertFailsWith;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.customer.api.CustomerApi;
import com.crateo.customer.api.dto.query.SuppliersQuery;
import com.crateo.customer.api.dto.result.SupplierSummary;
import com.crateo.customer.api.dto.result.SuppliersResult;
import com.crateo.inventory.api.InventoryQueryApi;
import com.crateo.inventory.api.dto.query.ProductsQuery;
import com.crateo.inventory.api.dto.result.FindProductsResult;
import com.crateo.inventory.api.dto.result.ProductSummary;
import com.crateo.inventory.api.dto.result.UnitSummary;
import com.crateo.order.core.model.PurchaseOrderDraft;
import com.crateo.order.core.model.PurchaseOrderLineInput;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tax.VatClass;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code PurchaseOrderReferences} with both ports mocked: it asks each module once, resolves every
 * line, and refuses repeated lines and unavailable suppliers, products and units.
 */
class PurchaseOrderReferencesTest {

    private static final String BLANK = "  ";

    private final CustomerApi customerApi = mock(CustomerApi.class);
    private final InventoryQueryApi inventoryQueryApi = mock(InventoryQueryApi.class);
    private final PurchaseOrderReferences references = new PurchaseOrderReferences(customerApi, inventoryQueryApi);

    private final UUID businessId = Ids.newId();
    private final UUID supplierId = Ids.newId();
    private final UUID productId = Ids.newId();
    private final UUID unitId = Ids.newId();

    /**
     * Verifies a valid request resolves to a draft with the supplier's name, the trimmed notes and the line's stored
     * names, using the product's VAT class when the line has none, and makes one call to each module.
     */
    @Test
    void resolvesAValidRequest() {
        suppliers(true);
        products(true, true, VatClass.ZERO_RATED);
        PurchaseOrderLineInput line = line(null);

        PurchaseOrderDraft draft = references.resolve(businessId, supplierId, " " + NOTES + " ", List.of(line));

        assertThat(draft.supplierId()).isEqualTo(supplierId);
        assertThat(draft.supplierName()).isEqualTo(SUPPLIER_NAME);
        assertThat(draft.notes()).isEqualTo(NOTES);
        assertThat(draft.lines()).singleElement().satisfies(resolved -> {
            assertThat(resolved.line()).isEqualTo(line);
            assertThat(resolved.sku()).isEqualTo(SKU);
            assertThat(resolved.productName()).isEqualTo(PRODUCT_NAME);
            assertThat(resolved.unitName()).isEqualTo(UNIT_NAME);
            assertThat(resolved.unitBaseQty()).isEqualTo(UNIT_BASE_QTY);
            assertThat(resolved.vatClass()).isEqualTo(VatClass.ZERO_RATED);
        });
        verify(customerApi).findSuppliers(new SuppliersQuery(businessId, Set.of(supplierId)));
        verify(inventoryQueryApi).findProducts(new ProductsQuery(businessId, Set.of(productId)));
    }

    /**
     * Verifies a VAT class on the line wins over the product's, and blank or missing notes become {@code null}.
     */
    @Test
    void prefersTheLinesVatClassAndDropsBlankNotes() {
        suppliers(true);
        products(true, true, VatClass.ZERO_RATED);

        PurchaseOrderDraft blank = references.resolve(businessId, supplierId, BLANK, List.of(line(VatClass.EXEMPT)));
        PurchaseOrderDraft missing = references.resolve(businessId, supplierId, null, List.of(line(null)));

        assertThat(blank.lines().getFirst().vatClass()).isEqualTo(VatClass.EXEMPT);
        assertThat(blank.notes()).isNull();
        assertThat(missing.notes()).isNull();
    }

    /**
     * Verifies the same product and unit on two lines is refused before any module is asked.
     */
    @Test
    void refusesARepeatedProductAndUnit() {
        List<PurchaseOrderLineInput> lines = List.of(line(null), line(VatClass.EXEMPT));

        assertFailsWith(() -> references.resolve(businessId, supplierId, null, lines),
                CommonErrorCode.VALIDATION_FAILED);
        verify(customerApi, never()).findSuppliers(any());
    }

    /**
     * Verifies two lines of the same product in different units are accepted, and the product is asked for once.
     */
    @Test
    void acceptsTheSameProductInTwoUnits() {
        suppliers(true);
        UUID packId = Ids.newId();
        when(inventoryQueryApi.findProducts(any())).thenReturn(new FindProductsResult(List.of(new ProductSummary(
                productId, SKU, PRODUCT_NAME, VatClass.STANDARD, true, List.of(
                new UnitSummary(unitId, UNIT_NAME, UNIT_BASE_QTY, true),
                new UnitSummary(packId, "Pack", 1L, true))))));
        List<PurchaseOrderLineInput> lines = List.of(line(null),
                new PurchaseOrderLineInput(productId, packId, QUANTITY, UNIT_COST_MINOR, null));

        PurchaseOrderDraft draft = references.resolve(businessId, supplierId, null, lines);

        assertThat(draft.lines()).hasSize(2);
        verify(inventoryQueryApi).findProducts(new ProductsQuery(businessId, Set.of(productId)));
    }

    /**
     * Verifies an unknown supplier and an inactive supplier are both refused.
     */
    @Test
    void refusesAnUnavailableSupplier() {
        when(customerApi.findSuppliers(any())).thenReturn(new SuppliersResult(List.of()));
        assertFailsWith(() -> references.resolve(businessId, supplierId, null, List.of(line(null))),
                CommonErrorCode.VALIDATION_FAILED);

        suppliers(false);
        assertFailsWith(() -> references.resolve(businessId, supplierId, null, List.of(line(null))),
                CommonErrorCode.VALIDATION_FAILED);
    }

    /**
     * Verifies an unknown product and an inactive product are both refused.
     */
    @Test
    void refusesAnUnavailableProduct() {
        suppliers(true);
        when(inventoryQueryApi.findProducts(any())).thenReturn(new FindProductsResult(List.of()));
        assertFailsWith(() -> references.resolve(businessId, supplierId, null, List.of(line(null))),
                CommonErrorCode.VALIDATION_FAILED);

        products(false, true, VatClass.STANDARD);
        assertFailsWith(() -> references.resolve(businessId, supplierId, null, List.of(line(null))),
                CommonErrorCode.VALIDATION_FAILED);
    }

    /**
     * Verifies a unit that is not the product's, and one that is inactive, are both refused.
     */
    @Test
    void refusesAnUnavailableUnit() {
        suppliers(true);
        products(true, false, VatClass.STANDARD);
        assertFailsWith(() -> references.resolve(businessId, supplierId, null, List.of(line(null))),
                CommonErrorCode.VALIDATION_FAILED);

        products(true, true, VatClass.STANDARD);
        PurchaseOrderLineInput otherUnit = new PurchaseOrderLineInput(productId, Ids.newId(), QUANTITY,
                UNIT_COST_MINOR, null);
        assertFailsWith(() -> references.resolve(businessId, supplierId, null, List.of(otherUnit)),
                CommonErrorCode.VALIDATION_FAILED);
    }

    /**
     * Builds a line for this test's product and unit.
     *
     * @param vatClass the VAT class asked for, or {@code null}
     * @return the line
     */
    private PurchaseOrderLineInput line(VatClass vatClass) {
        return new PurchaseOrderLineInput(productId, unitId, QUANTITY, UNIT_COST_MINOR, vatClass);
    }

    /**
     * Makes the customer port return this test's supplier.
     *
     * @param active whether the supplier is active
     */
    private void suppliers(boolean active) {
        when(customerApi.findSuppliers(any())).thenReturn(new SuppliersResult(List.of(
                new SupplierSummary(supplierId, SUPPLIER_NAME, active))));
    }

    /**
     * Makes the inventory port return this test's product with its one unit.
     *
     * @param productActive whether the product is active
     * @param unitActive    whether the unit is active
     * @param vatClass      the product's VAT class
     */
    private void products(boolean productActive, boolean unitActive, VatClass vatClass) {
        when(inventoryQueryApi.findProducts(any())).thenReturn(new FindProductsResult(List.of(new ProductSummary(
                productId, SKU, PRODUCT_NAME, vatClass, productActive,
                List.of(new UnitSummary(unitId, UNIT_NAME, UNIT_BASE_QTY, unitActive))))));
    }
}
