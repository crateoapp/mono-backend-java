package com.crateo.customer.core.controller;

import com.crateo.customer.core.dto.request.BusinessSettingsReq;
import com.crateo.customer.core.dto.response.BusinessSettingsRes;
import com.crateo.customer.core.model.BusinessSettings;
import com.crateo.customer.core.model.BusinessSettingsChange;
import com.crateo.customer.core.model.StoredBusinessSettings;
import com.crateo.customer.core.service.BusinessService;
import com.crateo.platform.contracts.response.ApiResult;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Settings of the signed-in user's business, for users allowed {@code BUSINESS_MANAGE}. The request runs in the
 * business's {@code TenantContext} scope, set from the access token.
 */
@RestController
@RequestMapping("/api/v1/business")
public class BusinessController {

    private final BusinessService businessService;

    /**
     * Creates the controller.
     *
     * @param businessService reads and saves the settings
     */
    public BusinessController(BusinessService businessService) {
        this.businessService = businessService;
    }

    /**
     * Returns the business's settings with the {@code version} a save must name.
     *
     * @param principal the signed-in user and their business
     * @return {@code 200} with the settings
     */
    @GetMapping
    @PreAuthorize("@authz.can('BUSINESS_MANAGE')")
    public ResponseEntity<ApiResult<BusinessSettingsRes>> get(@AuthenticationPrincipal CrateoPrincipal principal) {
        StoredBusinessSettings stored = businessService.getSettings(principal.tenant().value());
        return ResponseEntity.ok(ApiResult.of(BusinessSettingsRes.from(stored)));
    }

    /**
     * Replaces the business's settings if they are still at {@code body.version()}; otherwise {@code 409}.
     *
     * @param principal the signed-in user and their business
     * @param body      the version read and the new settings
     * @return {@code 200} with the saved settings at their new version
     */
    @PutMapping
    @PreAuthorize("@authz.can('BUSINESS_MANAGE')")
    public ResponseEntity<ApiResult<BusinessSettingsRes>> update(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @Valid @RequestBody BusinessSettingsReq body
    ) {
        BusinessSettingsChange change = new BusinessSettingsChange(principal.tenant().value(), body.version(),
                principal.userId(), BusinessSettings.from(body));
        StoredBusinessSettings saved = businessService.updateSettings(change);
        return ResponseEntity.ok(ApiResult.of(BusinessSettingsRes.from(saved)));
    }
}
