package com.crateo.inventory.core.controller;

import com.crateo.inventory.core.dto.request.StatusReq;
import com.crateo.inventory.core.dto.request.location.LocationPageReq;
import com.crateo.inventory.core.dto.request.location.LocationReq;
import com.crateo.inventory.core.dto.request.location.LocationUpdateReq;
import com.crateo.inventory.core.dto.response.location.LocationRes;
import com.crateo.inventory.core.model.location.LocationEdit;
import com.crateo.inventory.core.model.location.LocationListQuery;
import com.crateo.inventory.core.model.location.LocationStatusChange;
import com.crateo.inventory.core.model.location.NewLocation;
import com.crateo.inventory.core.model.location.StoredLocation;
import com.crateo.inventory.core.service.location.LocationService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The business's warehouses and branches, for users allowed {@code LOCATION_MANAGE}. The request runs in the
 * business's {@code TenantContext} scope, set from the access token, so another business's location answers
 * {@code 404}.
 */
@RestController
@RequestMapping("/api/v1/locations")
public class LocationController {

    private final LocationService locationService;

    /**
     * Creates the controller.
     *
     * @param locationService creates, lists and changes locations
     */
    public LocationController(LocationService locationService) {
        this.locationService = locationService;
    }

    /**
     * Lists the business's locations a page at a time, by creation in {@code query.getSortDir()}'s direction.
     *
     * @param query the cursor, page size, direction and optional filters
     * @return {@code 200} with the page
     */
    @GetMapping
    @PreAuthorize("@authz.can('LOCATION_MANAGE')")
    public ResponseEntity<ApiPage<LocationRes>> list(@Valid @ModelAttribute LocationPageReq query) {
        CursorPage<StoredLocation> page = locationService.list(new LocationListQuery(query.getActive(),
                query.getType(), query.pageRequest()));
        return ResponseEntity.ok(ApiPage.of(page, LocationRes::from));
    }

    /**
     * Adds an active location to the business.
     *
     * @param principal the signed-in user and their business
     * @param body      the name and type
     * @return {@code 201} with the new location
     */
    @PostMapping
    @PreAuthorize("@authz.can('LOCATION_MANAGE')")
    public ResponseEntity<ApiResult<LocationRes>> create(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @Valid @RequestBody LocationReq body
    ) {
        StoredLocation created = locationService.create(new NewLocation(principal.tenant().value(),
                principal.userId(), body.name(), body.type()));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResult.of(LocationRes.from(created)));
    }

    /**
     * Renames location {@code locationId} and sets its type, if it is still at {@code body.version()}.
     *
     * @param principal  the signed-in user
     * @param locationId the location
     * @param body       the version read, the name and the type
     * @return {@code 200} with the location at its new version
     */
    @PatchMapping("/{locationId}")
    @PreAuthorize("@authz.can('LOCATION_MANAGE')")
    public ResponseEntity<ApiResult<LocationRes>> update(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID locationId,
            @Valid @RequestBody LocationUpdateReq body
    ) {
        StoredLocation saved = locationService.update(new LocationEdit(locationId, body.version(), principal.userId(),
                body.name(), body.type()));
        return ResponseEntity.ok(ApiResult.of(LocationRes.from(saved)));
    }

    /**
     * Deactivates or reactivates location {@code locationId}, if it is still at {@code body.version()}.
     *
     * @param principal  the signed-in user
     * @param locationId the location
     * @param body       the version read and the new state
     * @return {@code 200} with the location, at its new version if it changed
     */
    @PatchMapping("/{locationId}/status")
    @PreAuthorize("@authz.can('LOCATION_MANAGE')")
    public ResponseEntity<ApiResult<LocationRes>> changeStatus(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID locationId,
            @Valid @RequestBody StatusReq body
    ) {
        StoredLocation saved = locationService.changeStatus(new LocationStatusChange(locationId, body.version(),
                principal.userId(), body.active()));
        return ResponseEntity.ok(ApiResult.of(LocationRes.from(saved)));
    }
}
