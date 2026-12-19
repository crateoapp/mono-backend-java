package com.crateo.customer.core.controller;

import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_ADDRESS;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_EMAIL;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NOTES;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_PHONE;
import static com.crateo.customer.core.CustomerTestFixtures.TIN;
import static com.crateo.customer.core.CustomerTestFixtures.VERSION;
import static com.crateo.customer.core.CustomerTestFixtures.supplier;
import static com.crateo.customer.core.CustomerTestFixtures.supplierDetails;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.customer.core.dto.request.StatusReq;
import com.crateo.customer.core.dto.request.SupplierPageReq;
import com.crateo.customer.core.dto.request.SupplierReq;
import com.crateo.customer.core.dto.request.SupplierUpdateReq;
import com.crateo.customer.core.dto.response.SupplierRes;
import com.crateo.customer.core.model.NewSupplier;
import com.crateo.customer.core.model.StoredSupplier;
import com.crateo.customer.core.model.SupplierEdit;
import com.crateo.customer.core.model.SupplierListQuery;
import com.crateo.customer.core.model.SupplierStatusChange;
import com.crateo.customer.core.service.SupplierService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.response.ApiPage;
import com.crateo.platform.contracts.response.ApiResult;
import com.crateo.platform.contracts.security.Permission;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Unit tests for {@code SupplierController} called directly, with its service mocked: every endpoint works on the
 * token's business, changes name the signed-in user, reads ask for {@code PURCHASE_VIEW} and changes for
 * {@code PURCHASE_EDIT}.
 */
class SupplierControllerTest {

    private static final String LIST = "list";
    private static final String GET = "get";
    private static final String CREATE = "create";
    private static final String UPDATE = "update";
    private static final String CHANGE_STATUS = "changeStatus";
    private static final String PURCHASE_VIEW_CHECK = "@authz.can('PURCHASE_VIEW')";
    private static final String PURCHASE_EDIT_CHECK = "@authz.can('PURCHASE_EDIT')";
    private static final String NEXT_CURSOR = "next";
    private static final long AUTH_VERSION = 1L;
    private static final String FIRST_NAME = "Ada";
    private static final String LAST_NAME = "Okafor";
    private static final String EMAIL = "ada@example.com";

    private final SupplierService supplierService = mock(SupplierService.class);
    private final SupplierController supplierController = new SupplierController(supplierService);

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID supplierId = Ids.newId();
    private final StoredSupplier stored = StoredSupplier.from(supplier(businessId));
    private final CrateoPrincipal principal = new CrateoPrincipal(userId, TenantId.of(businessId),
            Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL);

    /**
     * Verifies {@code GET} passes the filters and page to the service and answers {@code 200} with the page.
     */
    @Test
    void listsTheSuppliers() {
        SupplierPageReq query = new SupplierPageReq();
        query.setActive(true);
        query.setNamePrefix(SUPPLIER_NAME);
        CursorPage<StoredSupplier> page = CursorPage.of(List.of(stored), NEXT_CURSOR);
        when(supplierService.list(new SupplierListQuery(true, SUPPLIER_NAME, CursorPageRequest.first())))
                .thenReturn(page);

        ResponseEntity<ApiPage<SupplierRes>> response = supplierController.list(query);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiPage.of(page, SupplierRes::from));
    }

    /**
     * Verifies {@code GET /{supplierId}} reads the supplier and answers {@code 200} with it.
     */
    @Test
    void getsASupplier() {
        when(supplierService.get(supplierId)).thenReturn(stored);

        ResponseEntity<ApiResult<SupplierRes>> response = supplierController.get(supplierId);

        assertOk(response);
    }

    /**
     * Verifies {@code POST} creates the supplier for the token's business, by the signed-in user, and answers
     * {@code 201} with it.
     */
    @Test
    void createsASupplier() {
        when(supplierService.create(new NewSupplier(businessId, userId, supplierDetails()))).thenReturn(stored);
        SupplierReq body = new SupplierReq(SUPPLIER_NAME, SUPPLIER_PHONE, SUPPLIER_EMAIL, SUPPLIER_ADDRESS, TIN,
                SUPPLIER_NOTES);

        ResponseEntity<ApiResult<SupplierRes>> response = supplierController.create(principal, body);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(SupplierRes.from(stored)));
    }

    /**
     * Verifies {@code PUT /{supplierId}} saves the body's details at its version, by the signed-in user, and answers
     * {@code 200} with the supplier.
     */
    @Test
    void updatesASupplier() {
        when(supplierService.update(new SupplierEdit(supplierId, VERSION, userId, supplierDetails())))
                .thenReturn(stored);
        SupplierUpdateReq body = new SupplierUpdateReq(VERSION, SUPPLIER_NAME, SUPPLIER_PHONE, SUPPLIER_EMAIL,
                SUPPLIER_ADDRESS, TIN, SUPPLIER_NOTES);

        ResponseEntity<ApiResult<SupplierRes>> response = supplierController.update(principal, supplierId, body);

        assertOk(response);
    }

    /**
     * Verifies {@code PATCH /{supplierId}/status} sets the body's state at its version, by the signed-in user, and
     * answers {@code 200} with the supplier.
     */
    @Test
    void changesTheStatus() {
        when(supplierService.changeStatus(new SupplierStatusChange(supplierId, VERSION, userId, false)))
                .thenReturn(stored);

        ResponseEntity<ApiResult<SupplierRes>> response =
                supplierController.changeStatus(principal, supplierId, new StatusReq(VERSION, false));

        assertOk(response);
    }

    /**
     * Verifies the reads are guarded by the {@code authz} bean's {@code PURCHASE_VIEW} check.
     *
     * @throws NoSuchMethodException if a method is renamed
     */
    @Test
    void readsRequirePurchaseView() throws NoSuchMethodException {
        assertRequires(PURCHASE_VIEW_CHECK, Permission.PURCHASE_VIEW,
                SupplierController.class.getMethod(LIST, SupplierPageReq.class));
        assertRequires(PURCHASE_VIEW_CHECK, Permission.PURCHASE_VIEW,
                SupplierController.class.getMethod(GET, UUID.class));
    }

    /**
     * Verifies the changes are guarded by the {@code authz} bean's {@code PURCHASE_EDIT} check.
     *
     * @throws NoSuchMethodException if a method is renamed
     */
    @Test
    void changesRequirePurchaseEdit() throws NoSuchMethodException {
        assertRequires(PURCHASE_EDIT_CHECK, Permission.PURCHASE_EDIT,
                SupplierController.class.getMethod(CREATE, CrateoPrincipal.class, SupplierReq.class));
        assertRequires(PURCHASE_EDIT_CHECK, Permission.PURCHASE_EDIT, SupplierController.class.getMethod(UPDATE,
                CrateoPrincipal.class, UUID.class, SupplierUpdateReq.class));
        assertRequires(PURCHASE_EDIT_CHECK, Permission.PURCHASE_EDIT, SupplierController.class.getMethod(
                CHANGE_STATUS, CrateoPrincipal.class, UUID.class, StatusReq.class));
    }

    /**
     * Asserts {@code response} is {@code 200} with {@code stored}.
     *
     * @param response the controller's answer
     */
    private void assertOk(ResponseEntity<ApiResult<SupplierRes>> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(SupplierRes.from(stored)));
    }

    /**
     * Asserts {@code method} is guarded by {@code check}, which names {@code permission}.
     *
     * @param check      the expected expression
     * @param permission the permission it must name
     * @param method     the controller method
     */
    private static void assertRequires(String check, Permission permission, Method method) {
        assertThat(method.getAnnotation(PreAuthorize.class).value()).isEqualTo(check).contains(permission.name());
    }
}
