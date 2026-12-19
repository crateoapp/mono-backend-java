package com.crateo.order.core.controller;

import static com.crateo.order.core.OrderTestFixtures.LATER;
import static com.crateo.order.core.OrderTestFixtures.NOTES;
import static com.crateo.order.core.OrderTestFixtures.NOW;
import static com.crateo.order.core.OrderTestFixtures.QUANTITY;
import static com.crateo.order.core.OrderTestFixtures.UNIT_COST_MINOR;
import static com.crateo.order.core.OrderTestFixtures.purchaseOrder;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.order.core.dto.request.PurchaseOrderLineReq;
import com.crateo.order.core.dto.request.PurchaseOrderPageReq;
import com.crateo.order.core.dto.request.PurchaseOrderReq;
import com.crateo.order.core.dto.request.PurchaseOrderUpdateReq;
import com.crateo.order.core.dto.request.PurchaseOrderVersionReq;
import com.crateo.order.core.dto.response.PurchaseOrderDetailRes;
import com.crateo.order.core.dto.response.PurchaseOrderRes;
import com.crateo.order.core.enums.PurchaseOrderStatus;
import com.crateo.order.core.model.NewPurchaseOrder;
import com.crateo.order.core.model.PurchaseOrderEdit;
import com.crateo.order.core.model.PurchaseOrderLineInput;
import com.crateo.order.core.model.PurchaseOrderListQuery;
import com.crateo.order.core.model.PurchaseOrderStatusChange;
import com.crateo.order.core.model.StoredPurchaseOrder;
import com.crateo.order.core.model.StoredPurchaseOrderDetail;
import com.crateo.order.core.service.PurchaseOrderService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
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
 * Unit tests for {@code PurchaseOrderController} called directly, with its service mocked: every endpoint works on
 * the token's business and user, reads ask for {@code PURCHASE_VIEW} and changes for {@code PURCHASE_EDIT}.
 */
class PurchaseOrderControllerTest {

    private static final String PURCHASE_VIEW_CHECK = "@authz.can('PURCHASE_VIEW')";
    private static final String PURCHASE_EDIT_CHECK = "@authz.can('PURCHASE_EDIT')";
    private static final String NEXT_CURSOR = "next";
    private static final long VERSION = 3L;
    private static final long AUTH_VERSION = 1L;
    private static final String FIRST_NAME = "Ada";
    private static final String LAST_NAME = "Okafor";
    private static final String EMAIL = "ada@example.com";

    private final PurchaseOrderService purchaseOrderService = mock(PurchaseOrderService.class);
    private final PurchaseOrderController controller = new PurchaseOrderController(purchaseOrderService);

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID supplierId = Ids.newId();
    private final UUID productId = Ids.newId();
    private final UUID unitId = Ids.newId();
    private final StoredPurchaseOrderDetail stored = StoredPurchaseOrderDetail.from(purchaseOrder(businessId));
    private final UUID orderId = stored.order().id();
    private final CrateoPrincipal principal = new CrateoPrincipal(userId, TenantId.of(businessId),
            Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL);

    /**
     * Verifies {@code GET} passes every filter and the page to the service and answers {@code 200} with the page.
     */
    @Test
    void listsThePurchaseOrders() {
        PurchaseOrderPageReq query = new PurchaseOrderPageReq();
        query.setStatus(PurchaseOrderStatus.SENT);
        query.setSupplierId(supplierId);
        query.setCreatedFrom(NOW);
        query.setCreatedBefore(LATER);
        CursorPage<StoredPurchaseOrder> page = CursorPage.of(List.of(stored.order()), NEXT_CURSOR);
        when(purchaseOrderService.list(new PurchaseOrderListQuery(PurchaseOrderStatus.SENT, supplierId, NOW, LATER,
                CursorPageRequest.first()))).thenReturn(page);

        ResponseEntity<ApiPage<PurchaseOrderRes>> response = controller.list(query);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiPage.of(page, PurchaseOrderRes::from));
    }

    /**
     * Verifies {@code GET /{id}} reads the order and answers {@code 200} with it and its lines.
     */
    @Test
    void getsAPurchaseOrder() {
        when(purchaseOrderService.get(orderId)).thenReturn(stored);

        assertOk(controller.get(orderId));
    }

    /**
     * Verifies {@code POST} creates the order for the token's business, by the signed-in user, under the request's key,
     * and answers {@code 201}.
     */
    @Test
    void createsAPurchaseOrder() {
        IdempotencyKey key = IdempotencyKey.of(Ids.newId());
        PurchaseOrderLineReq line = new PurchaseOrderLineReq(productId, unitId, QUANTITY, UNIT_COST_MINOR, null);
        List<PurchaseOrderLineInput> inputs = List.of(line.toInput());
        when(purchaseOrderService.create(new NewPurchaseOrder(businessId, userId, key, supplierId, NOTES, inputs)))
                .thenReturn(stored);

        ResponseEntity<ApiResult<PurchaseOrderDetailRes>> response = controller.create(principal, key.value(),
                new PurchaseOrderReq(supplierId, NOTES, List.of(line)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(PurchaseOrderDetailRes.from(stored)));
    }

    /**
     * Verifies {@code PUT /{id}} saves the body at its version, in the token's business, by the signed-in user.
     */
    @Test
    void updatesAPurchaseOrder() {
        PurchaseOrderLineReq line = new PurchaseOrderLineReq(productId, unitId, QUANTITY, UNIT_COST_MINOR, null);
        when(purchaseOrderService.update(new PurchaseOrderEdit(businessId, orderId, VERSION, userId, supplierId,
                NOTES, List.of(line.toInput())))).thenReturn(stored);

        assertOk(controller.update(principal, orderId,
                new PurchaseOrderUpdateReq(VERSION, supplierId, NOTES, List.of(line))));
    }

    /**
     * Verifies {@code POST /{id}/send} sends the order at the body's version, by the signed-in user.
     */
    @Test
    void sendsAPurchaseOrder() {
        when(purchaseOrderService.send(new PurchaseOrderStatusChange(orderId, VERSION, userId))).thenReturn(stored);

        assertOk(controller.send(principal, orderId, new PurchaseOrderVersionReq(VERSION)));
    }

    /**
     * Verifies {@code POST /{id}/cancel} cancels the order at the body's version, by the signed-in user.
     */
    @Test
    void cancelsAPurchaseOrder() {
        when(purchaseOrderService.cancel(new PurchaseOrderStatusChange(orderId, VERSION, userId)))
                .thenReturn(stored);

        assertOk(controller.cancel(principal, orderId, new PurchaseOrderVersionReq(VERSION)));
    }

    /**
     * Verifies the reads are guarded by {@code PURCHASE_VIEW} and every change by {@code PURCHASE_EDIT}.
     *
     * @throws NoSuchMethodException if a method is renamed
     */
    @Test
    void guardsReadsAndChanges() throws NoSuchMethodException {
        assertRequires(PURCHASE_VIEW_CHECK, Permission.PURCHASE_VIEW,
                PurchaseOrderController.class.getMethod("list", PurchaseOrderPageReq.class));
        assertRequires(PURCHASE_VIEW_CHECK, Permission.PURCHASE_VIEW,
                PurchaseOrderController.class.getMethod("get", UUID.class));
        assertRequires(PURCHASE_EDIT_CHECK, Permission.PURCHASE_EDIT, PurchaseOrderController.class.getMethod(
                "create", CrateoPrincipal.class, String.class, PurchaseOrderReq.class));
        assertRequires(PURCHASE_EDIT_CHECK, Permission.PURCHASE_EDIT, PurchaseOrderController.class.getMethod(
                "update", CrateoPrincipal.class, UUID.class, PurchaseOrderUpdateReq.class));
        assertRequires(PURCHASE_EDIT_CHECK, Permission.PURCHASE_EDIT, PurchaseOrderController.class.getMethod(
                "send", CrateoPrincipal.class, UUID.class, PurchaseOrderVersionReq.class));
        assertRequires(PURCHASE_EDIT_CHECK, Permission.PURCHASE_EDIT, PurchaseOrderController.class.getMethod(
                "cancel", CrateoPrincipal.class, UUID.class, PurchaseOrderVersionReq.class));
    }

    /**
     * Asserts {@code response} is {@code 200} with {@code stored} and its lines.
     *
     * @param response the controller's answer
     */
    private void assertOk(ResponseEntity<ApiResult<PurchaseOrderDetailRes>> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(PurchaseOrderDetailRes.from(stored)));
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
