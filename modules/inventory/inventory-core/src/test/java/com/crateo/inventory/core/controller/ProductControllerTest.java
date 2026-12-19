package com.crateo.inventory.core.controller;

import static com.crateo.inventory.core.InventoryTestFixtures.BARCODE;
import static com.crateo.inventory.core.InventoryTestFixtures.BASE_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.BASE_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.COST_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_QTY;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.PRODUCT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.REORDER_POINT;
import static com.crateo.inventory.core.InventoryTestFixtures.SKU;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.baseUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.packUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.product;
import static com.crateo.inventory.core.constant.product.ProductConstants.BASE_UNIT_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_COST_NOT_ALLOWED;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.inventory.core.dto.request.StatusReq;
import com.crateo.inventory.core.dto.request.product.BaseUnitReq;
import com.crateo.inventory.core.dto.request.product.PackUnitReq;
import com.crateo.inventory.core.dto.request.product.ProductPageReq;
import com.crateo.inventory.core.dto.request.product.ProductReq;
import com.crateo.inventory.core.dto.request.product.ProductUpdateReq;
import com.crateo.inventory.core.dto.request.product.UnitReq;
import com.crateo.inventory.core.dto.request.product.UnitUpdateReq;
import com.crateo.inventory.core.dto.response.product.ProductRes;
import com.crateo.platform.contracts.tax.VatClass;
import com.crateo.inventory.core.model.product.NewPackUnit;
import com.crateo.inventory.core.model.product.NewProduct;
import com.crateo.inventory.core.model.product.NewUnit;
import com.crateo.inventory.core.model.product.ProductDetails;
import com.crateo.inventory.core.model.product.ProductEdit;
import com.crateo.inventory.core.model.product.ProductListQuery;
import com.crateo.inventory.core.model.product.ProductStatusChange;
import com.crateo.inventory.core.model.product.StoredProduct;
import com.crateo.inventory.core.model.product.UnitEdit;
import com.crateo.inventory.core.model.product.UnitStatusChange;
import com.crateo.inventory.core.service.product.ProductService;
import com.crateo.inventory.core.service.product.ProductUnitService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.response.ApiPage;
import com.crateo.platform.contracts.response.ApiResult;
import com.crateo.platform.contracts.security.Permission;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import com.crateo.platform.security.authorization.Authz;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Unit tests for {@code ProductController} called directly, with its service and {@code Authz} mocked: every endpoint
 * works on the token's business, changes name the signed-in user, the cost is shown and may be set only with
 * {@code COST_VIEW}, reading asks for {@code PRODUCT_VIEW} and changes, units included, for {@code PRODUCT_EDIT}.
 */
class ProductControllerTest {

    private static final String LIST = "list";
    private static final String GET = "get";
    private static final String CREATE = "create";
    private static final String UPDATE = "update";
    private static final String CHANGE_STATUS = "changeStatus";
    private static final String ADD_UNIT = "addUnit";
    private static final String UPDATE_UNIT = "updateUnit";
    private static final String CHANGE_UNIT_STATUS = "changeUnitStatus";
    private static final String PRODUCT_VIEW_CHECK = "@authz.can('PRODUCT_VIEW')";
    private static final String PRODUCT_EDIT_CHECK = "@authz.can('PRODUCT_EDIT')";
    private static final String NEXT_CURSOR = "next";
    private static final long AUTH_VERSION = 1L;
    private static final String FIRST_NAME = "Ada";
    private static final String LAST_NAME = "Okafor";
    private static final String EMAIL = "ada@example.com";
    private static final VatClass VAT_CLASS = VatClass.STANDARD;

    private final ProductService productService = mock(ProductService.class);
    private final ProductUnitService productUnitService = mock(ProductUnitService.class);
    private final Authz authz = mock(Authz.class);
    private final ProductController productController = new ProductController(productService, productUnitService,
            provider(authz));

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID productId = Ids.newId();
    private final UUID categoryId = Ids.newId();
    private final UUID unitId = Ids.newId();
    private final StoredProduct stored = StoredProduct.from(product(businessId));
    private final CrateoPrincipal principal = new CrateoPrincipal(userId, TenantId.of(businessId),
            Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL);

    /**
     * Verifies {@code GET} passes the filters and page to the service and answers {@code 200} with the page, costs
     * shown to a user with {@code COST_VIEW}.
     */
    @Test
    void listsTheProductsWithCosts() {
        allowCost(true);
        ProductPageReq query = new ProductPageReq();
        query.setActive(true);
        query.setCategoryId(categoryId);
        query.setSku(SKU);
        query.setBarcode(BARCODE);
        CursorPage<StoredProduct> page = CursorPage.of(List.of(stored), NEXT_CURSOR);
        when(productService.list(new ProductListQuery(true, categoryId, SKU, BARCODE, CursorPageRequest.first())))
                .thenReturn(page);

        ResponseEntity<ApiPage<ProductRes>> response = productController.list(query);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiPage.of(page, product -> ProductRes.from(product, true)));
        assertThat(response.getBody().data().getFirst().avgCost()).isEqualTo(stored.avgCost());
    }

    /**
     * Verifies {@code GET} hides the costs from a user without {@code COST_VIEW}.
     */
    @Test
    void listHidesCostsWithoutCostView() {
        allowCost(false);
        CursorPage<StoredProduct> page = CursorPage.of(List.of(stored), null);
        when(productService.list(new ProductListQuery(null, null, null, null, CursorPageRequest.first())))
                .thenReturn(page);

        ResponseEntity<ApiPage<ProductRes>> response = productController.list(new ProductPageReq());

        assertThat(response.getBody().data().getFirst().avgCost()).isNull();
    }

    /**
     * Verifies {@code GET /{productId}} answers {@code 200} with the product, its cost hidden without
     * {@code COST_VIEW}.
     */
    @Test
    void getsAProduct() {
        allowCost(false);
        when(productService.get(productId)).thenReturn(stored);

        ResponseEntity<ApiResult<ProductRes>> response = productController.get(productId);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(ProductRes.from(stored, false)));
    }

    /**
     * Verifies {@code POST} with a cost, by a user with {@code COST_VIEW}, creates the product with its base unit
     * holding one base unit and its pack units, for the token's business, and answers {@code 201} showing the cost.
     */
    @Test
    void createsAProductWithItsUnits() {
        allowCost(true);
        ProductDetails details = new ProductDetails(SKU, PRODUCT_NAME, categoryId, BARCODE, VAT_CLASS,
                REORDER_POINT);
        when(productService.create(new NewProduct(businessId, userId, details, COST_PRICE, baseUnit(),
                List.of(packUnit())))).thenReturn(stored);
        ProductReq body = new ProductReq(SKU, PRODUCT_NAME, categoryId, BARCODE, VAT_CLASS, REORDER_POINT, COST_PRICE,
                new BaseUnitReq(BASE_UNIT_NAME, BASE_SELL_PRICE),
                List.of(new PackUnitReq(PACK_UNIT_NAME, PACK_QTY, PACK_SELL_PRICE)));

        ResponseEntity<ApiResult<ProductRes>> response = productController.create(principal, body);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(ProductRes.from(stored, true)));
    }

    /**
     * Verifies {@code POST} leaving out the cost, reorder point and pack units creates the product with no cost, a
     * zero reorder point and only its base unit, and hides the cost from a user without {@code COST_VIEW}.
     */
    @Test
    void createsAProductWithDefaults() {
        allowCost(false);
        ProductDetails details = new ProductDetails(SKU, PRODUCT_NAME, null, null, VAT_CLASS, MIN_AMOUNT);
        NewUnit baseUnit = new NewUnit(BASE_UNIT_NAME, BASE_UNIT_QTY, null);
        when(productService.create(new NewProduct(businessId, userId, details, null, baseUnit, List.of())))
                .thenReturn(stored);
        ProductReq body = new ProductReq(SKU, PRODUCT_NAME, null, null, VAT_CLASS, null, null,
                new BaseUnitReq(BASE_UNIT_NAME, null), null);

        ResponseEntity<ApiResult<ProductRes>> response = productController.create(principal, body);

        assertThat(response.getBody()).isEqualTo(ApiResult.of(ProductRes.from(stored, false)));
    }

    /**
     * Verifies {@code POST} setting a cost without {@code COST_VIEW} is {@code FORBIDDEN} and creates nothing.
     */
    @Test
    void createWithCostNeedsCostView() {
        allowCost(false);
        ProductReq body = new ProductReq(SKU, PRODUCT_NAME, null, null, VAT_CLASS, null, COST_PRICE,
                new BaseUnitReq(BASE_UNIT_NAME, null), null);

        Throwable thrown = catchThrowable(() -> productController.create(principal, body));

        assertForbidden(thrown);
        verifyNoInteractions(productService);
    }

    /**
     * Verifies {@code PATCH /{productId}} saves the body's details and cost at its version, by the signed-in user,
     * and answers {@code 200} showing the cost.
     */
    @Test
    void updatesAProduct() {
        allowCost(true);
        ProductDetails details = new ProductDetails(SKU, PRODUCT_NAME, categoryId, BARCODE, VAT_CLASS,
                REORDER_POINT);
        when(productService.update(new ProductEdit(productId, VERSION, userId, details, COST_PRICE)))
                .thenReturn(stored);

        ResponseEntity<ApiResult<ProductRes>> response = productController.update(principal, productId,
                updateBody(COST_PRICE));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(ProductRes.from(stored, true)));
    }

    /**
     * Verifies {@code PATCH /{productId}} setting a cost without {@code COST_VIEW} is {@code FORBIDDEN} and changes
     * nothing.
     */
    @Test
    void updateWithCostNeedsCostView() {
        allowCost(false);

        Throwable thrown = catchThrowable(() -> productController.update(principal, productId,
                updateBody(COST_PRICE)));

        assertForbidden(thrown);
        verifyNoInteractions(productService);
    }

    /**
     * Verifies {@code PATCH /{productId}/status} sets the body's state at its version, by the signed-in user, and
     * answers {@code 200} with the product.
     */
    @Test
    void changesTheStatus() {
        allowCost(true);
        when(productService.changeStatus(new ProductStatusChange(productId, VERSION, userId, false)))
                .thenReturn(stored);

        ResponseEntity<ApiResult<ProductRes>> response =
                productController.changeStatus(principal, productId, new StatusReq(VERSION, false));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(ProductRes.from(stored, true)));
    }

    /**
     * Verifies both reads are guarded by the {@code authz} bean's {@code PRODUCT_VIEW} check.
     *
     * @throws NoSuchMethodException if a method is renamed
     */
    @Test
    void readsRequireProductView() throws NoSuchMethodException {
        assertThat(guardOf(ProductController.class.getMethod(LIST, ProductPageReq.class)))
                .isEqualTo(PRODUCT_VIEW_CHECK)
                .contains(Permission.PRODUCT_VIEW.name());
        assertThat(guardOf(ProductController.class.getMethod(GET, UUID.class))).isEqualTo(PRODUCT_VIEW_CHECK);
    }

    /**
     * Verifies every change is guarded by the {@code authz} bean's {@code PRODUCT_EDIT} check.
     *
     * @throws NoSuchMethodException if a method is renamed
     */
    @Test
    void changesRequireProductEdit() throws NoSuchMethodException {
        assertThat(guardOf(ProductController.class.getMethod(CREATE, CrateoPrincipal.class, ProductReq.class)))
                .isEqualTo(PRODUCT_EDIT_CHECK)
                .contains(Permission.PRODUCT_EDIT.name());
        assertThat(guardOf(ProductController.class.getMethod(UPDATE, CrateoPrincipal.class, UUID.class,
                ProductUpdateReq.class))).isEqualTo(PRODUCT_EDIT_CHECK);
        assertThat(guardOf(ProductController.class.getMethod(CHANGE_STATUS, CrateoPrincipal.class, UUID.class,
                StatusReq.class))).isEqualTo(PRODUCT_EDIT_CHECK);
        assertThat(guardOf(ProductController.class.getMethod(ADD_UNIT, CrateoPrincipal.class, UUID.class,
                UnitReq.class))).isEqualTo(PRODUCT_EDIT_CHECK);
        assertThat(guardOf(ProductController.class.getMethod(UPDATE_UNIT, CrateoPrincipal.class, UUID.class,
                UUID.class, UnitUpdateReq.class))).isEqualTo(PRODUCT_EDIT_CHECK);
        assertThat(guardOf(ProductController.class.getMethod(CHANGE_UNIT_STATUS, CrateoPrincipal.class, UUID.class,
                UUID.class, StatusReq.class))).isEqualTo(PRODUCT_EDIT_CHECK);
    }

    /**
     * Verifies {@code POST /{productId}/units} adds the body's pack unit at its version, by the signed-in user, and
     * answers {@code 201} with the product, its cost shown to a user with {@code COST_VIEW}.
     */
    @Test
    void addsAUnit() {
        allowCost(true);
        NewUnit unit = new NewUnit(PACK_UNIT_NAME, PACK_QTY, PACK_SELL_PRICE);
        when(productUnitService.addUnit(new NewPackUnit(productId, VERSION, userId, unit))).thenReturn(stored);

        ResponseEntity<ApiResult<ProductRes>> response = productController.addUnit(principal, productId,
                new UnitReq(VERSION, PACK_UNIT_NAME, PACK_QTY, PACK_SELL_PRICE));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(ProductRes.from(stored, true)));
    }

    /**
     * Verifies {@code PATCH /{productId}/units/{unitId}} sets the body's name and price at its version, by the
     * signed-in user, and answers {@code 200} with the product, its cost hidden without {@code COST_VIEW}.
     */
    @Test
    void updatesAUnit() {
        allowCost(false);
        when(productUnitService.updateUnit(new UnitEdit(productId, unitId, VERSION, userId, PACK_UNIT_NAME, null)))
                .thenReturn(stored);

        ResponseEntity<ApiResult<ProductRes>> response = productController.updateUnit(principal, productId, unitId,
                new UnitUpdateReq(VERSION, PACK_UNIT_NAME, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(ProductRes.from(stored, false)));
    }

    /**
     * Verifies {@code PATCH /{productId}/units/{unitId}/status} sets the body's state at its version, by the
     * signed-in user, and answers {@code 200} with the product.
     */
    @Test
    void changesAUnitStatus() {
        allowCost(true);
        when(productUnitService.changeUnitStatus(new UnitStatusChange(productId, unitId, VERSION, userId, false)))
                .thenReturn(stored);

        ResponseEntity<ApiResult<ProductRes>> response = productController.changeUnitStatus(principal, productId,
                unitId, new StatusReq(VERSION, false));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(ProductRes.from(stored, true)));
    }

    /**
     * Makes the mocked {@code Authz} grant or refuse {@code COST_VIEW}.
     *
     * @param allowed whether the user has {@code COST_VIEW}
     */
    private void allowCost(boolean allowed) {
        when(authz.can(Permission.COST_VIEW)).thenReturn(allowed);
    }

    /**
     * Builds an update body at {@code VERSION} with the fixture details in {@code categoryId}.
     *
     * @param costPrice the cost, or {@code null} to keep it
     * @return the body
     */
    private ProductUpdateReq updateBody(Long costPrice) {
        return new ProductUpdateReq(VERSION, SKU, PRODUCT_NAME, categoryId, BARCODE, VAT_CLASS, REORDER_POINT,
                costPrice);
    }

    /**
     * Asserts {@code thrown} is {@code FORBIDDEN} with {@code DETAIL_COST_NOT_ALLOWED}.
     *
     * @param thrown what the call threw
     */
    private static void assertForbidden(Throwable thrown) {
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(DETAIL_COST_NOT_ALLOWED);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.FORBIDDEN);
    }

    /**
     * Returns the {@code PreAuthorize} expression on {@code method}.
     *
     * @param method the controller method
     * @return the expression
     */
    private static String guardOf(Method method) {
        return method.getAnnotation(PreAuthorize.class).value();
    }

    /**
     * Returns a provider that always gives {@code authz}.
     *
     * @param authz the mocked {@code Authz}
     * @return the provider
     */
    @SuppressWarnings("unchecked")
    private static ObjectProvider<Authz> provider(Authz authz) {
        ObjectProvider<Authz> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(authz);
        return provider;
    }
}
