package com.crateo.customer.core.controller;

import com.crateo.customer.core.dto.request.BusinessLogoReq;
import com.crateo.customer.core.dto.request.BusinessSettingsReq;
import com.crateo.customer.core.dto.request.BusinessVersionReq;
import com.crateo.customer.core.dto.response.BusinessSettingsRes;
import com.crateo.customer.core.model.BusinessLogoEdit;
import com.crateo.customer.core.model.BusinessSettings;
import com.crateo.customer.core.model.BusinessSettingsChange;
import com.crateo.customer.core.model.StoredBusinessSettings;
import com.crateo.customer.core.service.BusinessLogoService;
import com.crateo.customer.core.service.BusinessService;
import com.crateo.platform.contracts.response.ApiResult;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import jakarta.validation.Valid;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Settings and logo of the signed-in user's business, for users allowed {@code BUSINESS_MANAGE}. The request runs in
 * the business's {@code TenantContext} scope, set from the access token.
 */
@RestController
@RequestMapping("/api/v1/business")
public class BusinessController {

    private final BusinessService businessService;
    private final BusinessLogoService businessLogoService;

    /**
     * Creates the controller.
     *
     * @param businessService     reads and saves the settings
     * @param businessLogoService uploads, removes and links the logo
     */
    public BusinessController(BusinessService businessService, BusinessLogoService businessLogoService) {
        this.businessService = businessService;
        this.businessLogoService = businessLogoService;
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
        return ok(stored);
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
        return ok(saved);
    }

    /**
     * Uploads {@code body.file()} as the business's logo, replacing any other, if the business is still at
     * {@code body.version()}; otherwise {@code 409}.
     *
     * @param principal the signed-in user and their business
     * @param body      the version read and the image
     * @return {@code 200} with the settings at their new version and the logo's link
     * @throws IOException when the uploaded file cannot be read
     */
    @PutMapping(path = "/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@authz.can('BUSINESS_MANAGE')")
    public ResponseEntity<ApiResult<BusinessSettingsRes>> replaceLogo(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @Valid @ModelAttribute BusinessLogoReq body
    ) throws IOException {
        BusinessLogoEdit edit = new BusinessLogoEdit(principal.tenant().value(), body.version(), principal.userId());
        byte[] content = body.file().getBytes();
        StoredBusinessSettings saved = businessLogoService.replaceLogo(edit, content);
        return ok(saved);
    }

    /**
     * Removes the business's logo if the business is still at {@code query.getVersion()}; otherwise {@code 409}.
     *
     * @param principal the signed-in user and their business
     * @param query     the version read
     * @return {@code 200} with the settings, at their new version if a logo was removed
     */
    @DeleteMapping("/logo")
    @PreAuthorize("@authz.can('BUSINESS_MANAGE')")
    public ResponseEntity<ApiResult<BusinessSettingsRes>> removeLogo(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @Valid @ModelAttribute BusinessVersionReq query
    ) {
        BusinessLogoEdit edit = new BusinessLogoEdit(principal.tenant().value(), query.getVersion(),
                principal.userId());
        StoredBusinessSettings saved = businessLogoService.removeLogo(edit);
        return ok(saved);
    }

    /**
     * Answers {@code 200} with {@code stored} and the link to its logo.
     *
     * @param stored the business's settings
     * @return the response
     */
    private ResponseEntity<ApiResult<BusinessSettingsRes>> ok(StoredBusinessSettings stored) {
        String logoUrl = businessLogoService.logoUrl(stored);
        return ResponseEntity.ok(ApiResult.of(BusinessSettingsRes.from(stored, logoUrl)));
    }
}
