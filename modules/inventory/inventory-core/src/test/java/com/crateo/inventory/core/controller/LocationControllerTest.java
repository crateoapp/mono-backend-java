package com.crateo.inventory.core.controller;

import static com.crateo.inventory.core.InventoryTestFixtures.BRANCH_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.branch;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.inventory.core.dto.request.StatusReq;
import com.crateo.inventory.core.dto.request.location.LocationPageReq;
import com.crateo.inventory.core.dto.request.location.LocationReq;
import com.crateo.inventory.core.dto.request.location.LocationUpdateReq;
import com.crateo.inventory.core.dto.response.location.LocationRes;
import com.crateo.inventory.core.enums.LocationType;
import com.crateo.inventory.core.model.location.LocationEdit;
import com.crateo.inventory.core.model.location.LocationListQuery;
import com.crateo.inventory.core.model.location.LocationStatusChange;
import com.crateo.inventory.core.model.location.NewLocation;
import com.crateo.inventory.core.model.location.StoredLocation;
import com.crateo.inventory.core.service.location.LocationService;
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
 * Unit tests for {@code LocationController} called directly, with its service mocked: every endpoint works on the
 * token's business, changes name the signed-in user, and all ask for {@code LOCATION_MANAGE}.
 */
class LocationControllerTest {

    private static final String LIST = "list";
    private static final String CREATE = "create";
    private static final String UPDATE = "update";
    private static final String CHANGE_STATUS = "changeStatus";
    private static final String LOCATION_MANAGE_CHECK = "@authz.can('LOCATION_MANAGE')";
    private static final String NEXT_CURSOR = "next";
    private static final LocationType TYPE = LocationType.BRANCH;
    private static final long AUTH_VERSION = 1L;
    private static final String FIRST_NAME = "Ada";
    private static final String LAST_NAME = "Okafor";
    private static final String EMAIL = "ada@example.com";

    private final LocationService locationService = mock(LocationService.class);
    private final LocationController locationController = new LocationController(locationService);

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID locationId = Ids.newId();
    private final StoredLocation stored = StoredLocation.from(branch(businessId));
    private final CrateoPrincipal principal = new CrateoPrincipal(userId, TenantId.of(businessId),
            Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL);

    /**
     * Verifies {@code GET} passes the filters and page to the service and answers {@code 200} with the page.
     */
    @Test
    void listsTheLocations() {
        LocationPageReq query = new LocationPageReq();
        query.setActive(true);
        query.setType(TYPE);
        CursorPage<StoredLocation> page = CursorPage.of(List.of(stored), NEXT_CURSOR);
        when(locationService.list(new LocationListQuery(true, TYPE, CursorPageRequest.first()))).thenReturn(page);

        ResponseEntity<ApiPage<LocationRes>> response = locationController.list(query);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiPage.of(page, LocationRes::from));
    }

    /**
     * Verifies {@code POST} creates the location for the token's business, by the signed-in user, and answers
     * {@code 201} with it.
     */
    @Test
    void createsALocation() {
        when(locationService.create(new NewLocation(businessId, userId, BRANCH_NAME, TYPE))).thenReturn(stored);

        ResponseEntity<ApiResult<LocationRes>> response =
                locationController.create(principal, new LocationReq(BRANCH_NAME, TYPE));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(LocationRes.from(stored)));
    }

    /**
     * Verifies {@code PATCH /{locationId}} saves the body's details at its version, by the signed-in user, and
     * answers {@code 200} with the location.
     */
    @Test
    void updatesALocation() {
        when(locationService.update(new LocationEdit(locationId, VERSION, userId, BRANCH_NAME, TYPE)))
                .thenReturn(stored);

        ResponseEntity<ApiResult<LocationRes>> response =
                locationController.update(principal, locationId, new LocationUpdateReq(VERSION, BRANCH_NAME, TYPE));

        assertOk(response);
    }

    /**
     * Verifies {@code PATCH /{locationId}/status} sets the body's state at its version, by the signed-in user, and
     * answers {@code 200} with the location.
     */
    @Test
    void changesTheStatus() {
        when(locationService.changeStatus(new LocationStatusChange(locationId, VERSION, userId, false)))
                .thenReturn(stored);

        ResponseEntity<ApiResult<LocationRes>> response =
                locationController.changeStatus(principal, locationId, new StatusReq(VERSION, false));

        assertOk(response);
    }

    /**
     * Verifies {@code GET} is guarded by the {@code authz} bean's {@code LOCATION_MANAGE} check.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void listRequiresLocationManage() throws NoSuchMethodException {
        assertThat(LocationController.class.getMethod(LIST, LocationPageReq.class)
                .getAnnotation(PreAuthorize.class).value())
                .isEqualTo(LOCATION_MANAGE_CHECK)
                .contains(Permission.LOCATION_MANAGE.name());
    }

    /**
     * Verifies {@code POST} is guarded by the {@code authz} bean's {@code LOCATION_MANAGE} check.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void createRequiresLocationManage() throws NoSuchMethodException {
        assertRequiresLocationManage(
                LocationController.class.getMethod(CREATE, CrateoPrincipal.class, LocationReq.class));
    }

    /**
     * Verifies {@code PATCH /{locationId}} is guarded by the {@code authz} bean's {@code LOCATION_MANAGE} check.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void updateRequiresLocationManage() throws NoSuchMethodException {
        assertRequiresLocationManage(LocationController.class.getMethod(UPDATE, CrateoPrincipal.class, UUID.class,
                LocationUpdateReq.class));
    }

    /**
     * Verifies {@code PATCH /{locationId}/status} is guarded by the {@code authz} bean's {@code LOCATION_MANAGE}
     * check.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void changeStatusRequiresLocationManage() throws NoSuchMethodException {
        assertRequiresLocationManage(LocationController.class.getMethod(CHANGE_STATUS, CrateoPrincipal.class,
                UUID.class, StatusReq.class));
    }

    /**
     * Asserts {@code response} is {@code 200} with {@code stored}.
     *
     * @param response the controller's answer
     */
    private void assertOk(ResponseEntity<ApiResult<LocationRes>> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(LocationRes.from(stored)));
    }

    /**
     * Asserts {@code method} is guarded by {@code LOCATION_MANAGE_CHECK}.
     *
     * @param method the controller method
     */
    private static void assertRequiresLocationManage(Method method) {
        assertThat(method.getAnnotation(PreAuthorize.class).value()).isEqualTo(LOCATION_MANAGE_CHECK);
    }
}
