package com.crateo.customer.core.controller;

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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The business's suppliers: read by users allowed {@code PURCHASE_VIEW}, changed by those allowed
 * {@code PURCHASE_EDIT}. The request runs in the business's {@code TenantContext} scope, set from the access token,
 * so another business's supplier answers {@code 404}.
 */
@RestController
@RequestMapping("/api/v1/suppliers")
public class SupplierController {

    private final SupplierService supplierService;

    /**
     * Creates the controller.
     *
     * @param supplierService creates, lists and changes suppliers
     */
    public SupplierController(SupplierService supplierService) {
        this.supplierService = supplierService;
    }

    /**
     * Lists the business's suppliers a page at a time, by creation in {@code query.getSortDir()}'s direction.
     *
     * @param query the cursor, page size, direction and optional filters
     * @return {@code 200} with the page
     */
    @GetMapping
    @PreAuthorize("@authz.can('PURCHASE_VIEW')")
    public ResponseEntity<ApiPage<SupplierRes>> list(@Valid @ModelAttribute SupplierPageReq query) {
        CursorPage<StoredSupplier> page = supplierService.list(new SupplierListQuery(query.getActive(),
                query.getNamePrefix(), query.pageRequest()));
        return ResponseEntity.ok(ApiPage.of(page, SupplierRes::from));
    }

    /**
     * Returns supplier {@code supplierId}.
     *
     * @param supplierId the supplier
     * @return {@code 200} with the supplier
     */
    @GetMapping("/{supplierId}")
    @PreAuthorize("@authz.can('PURCHASE_VIEW')")
    public ResponseEntity<ApiResult<SupplierRes>> get(@PathVariable UUID supplierId) {
        StoredSupplier stored = supplierService.get(supplierId);
        return ResponseEntity.ok(ApiResult.of(SupplierRes.from(stored)));
    }

    /**
     * Adds an active supplier to the business.
     *
     * @param principal the signed-in user and their business
     * @param body      the supplier's details
     * @return {@code 201} with the new supplier
     */
    @PostMapping
    @PreAuthorize("@authz.can('PURCHASE_EDIT')")
    public ResponseEntity<ApiResult<SupplierRes>> create(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @Valid @RequestBody SupplierReq body
    ) {
        StoredSupplier created = supplierService.create(new NewSupplier(principal.tenant().value(),
                principal.userId(), body.toDetails()));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResult.of(SupplierRes.from(created)));
    }

    /**
     * Replaces the details of supplier {@code supplierId}, if it is still at {@code body.version()}.
     *
     * @param principal  the signed-in user
     * @param supplierId the supplier
     * @param body       the version read and the new details
     * @return {@code 200} with the supplier at its new version
     */
    @PutMapping("/{supplierId}")
    @PreAuthorize("@authz.can('PURCHASE_EDIT')")
    public ResponseEntity<ApiResult<SupplierRes>> update(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID supplierId,
            @Valid @RequestBody SupplierUpdateReq body
    ) {
        StoredSupplier saved = supplierService.update(new SupplierEdit(supplierId, body.version(),
                principal.userId(), body.toDetails()));
        return ResponseEntity.ok(ApiResult.of(SupplierRes.from(saved)));
    }

    /**
     * Deactivates or reactivates supplier {@code supplierId}, if it is still at {@code body.version()}.
     *
     * @param principal  the signed-in user
     * @param supplierId the supplier
     * @param body       the version read and the new state
     * @return {@code 200} with the supplier, at its new version if it changed
     */
    @PatchMapping("/{supplierId}/status")
    @PreAuthorize("@authz.can('PURCHASE_EDIT')")
    public ResponseEntity<ApiResult<SupplierRes>> changeStatus(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID supplierId,
            @Valid @RequestBody StatusReq body
    ) {
        StoredSupplier saved = supplierService.changeStatus(new SupplierStatusChange(supplierId, body.version(),
                principal.userId(), body.active()));
        return ResponseEntity.ok(ApiResult.of(SupplierRes.from(saved)));
    }
}
