package com.crateo.customer.core.controller;

import static com.crateo.customer.core.CustomerTestFixtures.SETTINGS;
import static com.crateo.customer.core.CustomerTestFixtures.VERSION;
import static com.crateo.customer.core.CustomerTestFixtures.settingsReq;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.customer.core.dto.request.BusinessSettingsReq;
import com.crateo.customer.core.dto.response.BusinessSettingsRes;
import com.crateo.customer.core.model.BusinessSettingsChange;
import com.crateo.customer.core.model.StoredBusinessSettings;
import com.crateo.customer.core.service.BusinessService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.response.ApiResult;
import com.crateo.platform.contracts.security.Permission;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Unit tests for {@code BusinessController} called directly, with {@code BusinessService} mocked: both endpoints work
 * on the token's business, the save names the signed-in user, and both ask for {@code BUSINESS_MANAGE}.
 */
class BusinessControllerTest {

    private static final String GET = "get";
    private static final String UPDATE = "update";
    private static final String BUSINESS_MANAGE_CHECK = "@authz.can('BUSINESS_MANAGE')";
    private static final long AUTH_VERSION = 1L;
    private static final String FIRST_NAME = "Ada";
    private static final String LAST_NAME = "Okafor";
    private static final String EMAIL = "ada@example.com";

    private final BusinessService businessService = mock(BusinessService.class);
    private final BusinessController businessController = new BusinessController(businessService);

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final CrateoPrincipal principal = new CrateoPrincipal(userId, TenantId.of(businessId),
            Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL);

    /**
     * Verifies {@code GET} reads the token's business and answers {@code 200} with its settings.
     */
    @Test
    void getsTheSettings() {
        StoredBusinessSettings stored = StoredBusinessSettings.of(businessId, SETTINGS, VERSION);
        when(businessService.getSettings(businessId)).thenReturn(stored);

        ResponseEntity<ApiResult<BusinessSettingsRes>> response = businessController.get(principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(BusinessSettingsRes.from(stored)));
    }

    /**
     * Verifies {@code PUT} saves the body's settings for the token's business at the body's version, by the signed-in
     * user, and answers {@code 200} with the saved settings.
     */
    @Test
    void updatesTheSettings() {
        BusinessSettingsReq body = settingsReq();
        StoredBusinessSettings saved = StoredBusinessSettings.of(businessId, SETTINGS, VERSION + 1);
        when(businessService.updateSettings(new BusinessSettingsChange(businessId, VERSION, userId, SETTINGS)))
                .thenReturn(saved);

        ResponseEntity<ApiResult<BusinessSettingsRes>> response = businessController.update(principal, body);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(BusinessSettingsRes.from(saved)));
    }

    /**
     * Verifies {@code GET} is guarded by the {@code authz} bean's {@code BUSINESS_MANAGE} check.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void getRequiresBusinessManage() throws NoSuchMethodException {
        assertThat(BusinessController.class.getMethod(GET, CrateoPrincipal.class)
                .getAnnotation(PreAuthorize.class).value())
                .isEqualTo(BUSINESS_MANAGE_CHECK)
                .contains(Permission.BUSINESS_MANAGE.name());
    }

    /**
     * Verifies {@code PUT} is guarded by the {@code authz} bean's {@code BUSINESS_MANAGE} check.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void updateRequiresBusinessManage() throws NoSuchMethodException {
        assertThat(BusinessController.class.getMethod(UPDATE, CrateoPrincipal.class, BusinessSettingsReq.class)
                .getAnnotation(PreAuthorize.class).value())
                .isEqualTo(BUSINESS_MANAGE_CHECK);
    }
}
