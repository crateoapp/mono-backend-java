package com.crateo.order.core.controller;

import static com.crateo.platform.security.SecurityConstants.HEADER_IDEMPOTENCY_KEY;

import com.crateo.order.core.dto.request.PurchaseOrderPageReq;
import com.crateo.order.core.dto.request.PurchaseOrderReq;
import com.crateo.order.core.dto.request.PurchaseOrderUpdateReq;
import com.crateo.order.core.dto.request.PurchaseOrderVersionReq;
import com.crateo.order.core.dto.response.PurchaseOrderDetailRes;
import com.crateo.order.core.dto.response.PurchaseOrderRes;
import com.crateo.order.core.model.NewPurchaseOrder;
import com.crateo.order.core.model.PurchaseOrderEdit;
import com.crateo.order.core.model.PurchaseOrderListQuery;
import com.crateo.order.core.model.PurchaseOrderStatusChange;
import com.crateo.order.core.model.StoredPurchaseOrder;
import com.crateo.order.core.model.StoredPurchaseOrderDetail;
import com.crateo.order.core.service.PurchaseOrderService;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.response.ApiPage;
import com.crateo.platform.contracts.response.ApiResult;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The business's purchase orders: read by users allowed {@code PURCHASE_VIEW}, written, sent and cancelled by those
 * allowed {@code PURCHASE_EDIT}. The request runs in the business's {@code TenantContext} scope, set from the access
 * token, so another business's order answers {@code 404}. Unit costs are shown to everyone allowed
 * {@code PURCHASE_VIEW}, since they are the order's own content.
 */
@RestController
@RequestMapping("/api/v1/purchase-orders")
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;

    /**
     * Creates the controller.
     *
     * @param purchaseOrderService writes, sends, cancels, lists and reads purchase orders
     */
    public PurchaseOrderController(PurchaseOrderService purchaseOrderService) {
        this.purchaseOrderService = purchaseOrderService;
    }

    /**
     * Lists the business's purchase orders a page at a time, by creation in {@code query.getSortDir()}'s direction.
     *
     * @param query the cursor, page size, direction and optional filters
     * @return {@code 200} with the page, without lines
     */
    @GetMapping
    @PreAuthorize("@authz.can('PURCHASE_VIEW')")
    public ResponseEntity<ApiPage<PurchaseOrderRes>> list(@Valid @ModelAttribute PurchaseOrderPageReq query) {
        CursorPage<StoredPurchaseOrder> page = purchaseOrderService.list(new PurchaseOrderListQuery(query.getStatus(),
                query.getSupplierId(), query.getCreatedFrom(), query.getCreatedBefore(), query.pageRequest()));
        return ResponseEntity.ok(ApiPage.of(page, PurchaseOrderRes::from));
    }

    /**
     * Returns purchase order {@code purchaseOrderId} with its lines.
     *
     * @param purchaseOrderId the order
     * @return {@code 200} with the order and its lines
     */
    @GetMapping("/{purchaseOrderId}")
    @PreAuthorize("@authz.can('PURCHASE_VIEW')")
    public ResponseEntity<ApiResult<PurchaseOrderDetailRes>> get(@PathVariable UUID purchaseOrderId) {
        return ResponseEntity.ok(ApiResult.of(PurchaseOrderDetailRes.from(purchaseOrderService.get(purchaseOrderId))));
    }

    /**
     * Writes a new draft order.
     *
     * @param principal      the signed-in user and their business
     * @param idempotencyKey the request's key
     * @param body           the supplier, notes and lines
     * @return {@code 201} with the order and its lines
     */
    @PostMapping
    @PreAuthorize("@authz.can('PURCHASE_EDIT')")
    public ResponseEntity<ApiResult<PurchaseOrderDetailRes>> create(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @RequestHeader(HEADER_IDEMPOTENCY_KEY) String idempotencyKey,
            @Valid @RequestBody PurchaseOrderReq body
    ) {
        StoredPurchaseOrderDetail created = purchaseOrderService.create(new NewPurchaseOrder(
                principal.tenant().value(), principal.userId(), IdempotencyKey.of(idempotencyKey),
                body.supplierId(), body.notes(), body.toInputs()));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResult.of(PurchaseOrderDetailRes.from(created)));
    }

    /**
     * Replaces the supplier, notes and lines of draft {@code purchaseOrderId}, if it is still at
     * {@code body.version()}.
     *
     * @param principal       the signed-in user and their business
     * @param purchaseOrderId the draft
     * @param body            the version read, the supplier, notes and lines
     * @return {@code 200} with the order and its lines at their new version
     */
    @PutMapping("/{purchaseOrderId}")
    @PreAuthorize("@authz.can('PURCHASE_EDIT')")
    public ResponseEntity<ApiResult<PurchaseOrderDetailRes>> update(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID purchaseOrderId,
            @Valid @RequestBody PurchaseOrderUpdateReq body
    ) {
        StoredPurchaseOrderDetail saved = purchaseOrderService.update(new PurchaseOrderEdit(
                principal.tenant().value(), purchaseOrderId, body.version(), principal.userId(), body.supplierId(),
                body.notes(), body.toInputs()));
        return ResponseEntity.ok(ApiResult.of(PurchaseOrderDetailRes.from(saved)));
    }

    /**
     * Sends draft {@code purchaseOrderId} to its supplier, if it is still at {@code body.version()}.
     *
     * @param principal       the signed-in user
     * @param purchaseOrderId the draft
     * @param body            the version read
     * @return {@code 200} with the order and its lines, at their new version if it changed
     */
    @PostMapping("/{purchaseOrderId}/send")
    @PreAuthorize("@authz.can('PURCHASE_EDIT')")
    public ResponseEntity<ApiResult<PurchaseOrderDetailRes>> send(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID purchaseOrderId,
            @Valid @RequestBody PurchaseOrderVersionReq body
    ) {
        StoredPurchaseOrderDetail sent = purchaseOrderService.send(new PurchaseOrderStatusChange(purchaseOrderId,
                body.version(), principal.userId()));
        return ResponseEntity.ok(ApiResult.of(PurchaseOrderDetailRes.from(sent)));
    }

    /**
     * Cancels draft or sent order {@code purchaseOrderId}, if it is still at {@code body.version()}.
     *
     * @param principal       the signed-in user
     * @param purchaseOrderId the order
     * @param body            the version read
     * @return {@code 200} with the order and its lines, at their new version if it changed
     */
    @PostMapping("/{purchaseOrderId}/cancel")
    @PreAuthorize("@authz.can('PURCHASE_EDIT')")
    public ResponseEntity<ApiResult<PurchaseOrderDetailRes>> cancel(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID purchaseOrderId,
            @Valid @RequestBody PurchaseOrderVersionReq body
    ) {
        StoredPurchaseOrderDetail cancelled = purchaseOrderService.cancel(new PurchaseOrderStatusChange(
                purchaseOrderId, body.version(), principal.userId()));
        return ResponseEntity.ok(ApiResult.of(PurchaseOrderDetailRes.from(cancelled)));
    }
}
