package com.crateo.customer.core.controller;

import static com.crateo.customer.core.CustomerTestFixtures.LOGO_URL;
import static com.crateo.customer.core.CustomerTestFixtures.SETTINGS;
import static com.crateo.customer.core.CustomerTestFixtures.VERSION;
import static com.crateo.customer.core.CustomerTestFixtures.settingsReq;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.customer.core.dto.request.BusinessLogoReq;
import com.crateo.customer.core.dto.request.BusinessSettingsReq;
import com.crateo.customer.core.dto.request.BusinessVersionReq;
import com.crateo.customer.core.dto.response.BusinessSettingsRes;
import com.crateo.customer.core.model.BusinessLogoEdit;
import com.crateo.customer.core.model.BusinessSettingsChange;
import com.crateo.customer.core.model.StoredBusinessSettings;
import com.crateo.customer.core.service.BusinessLogoService;
import com.crateo.customer.core.service.BusinessService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.response.ApiResult;
import com.crateo.platform.contracts.security.Permission;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Unit tests for {@code BusinessController} called directly, with its services mocked: every endpoint works on the
 * token's business, changes name the signed-in user, answers carry the logo's link, and all ask for
 * {@code BUSINESS_MANAGE}.
 */
class BusinessControllerTest {

    private static final String GET = "get";
    private static final String UPDATE = "update";
    private static final String REPLACE_LOGO = "replaceLogo";
    private static final String REMOVE_LOGO = "removeLogo";
    private static final String BUSINESS_MANAGE_CHECK = "@authz.can('BUSINESS_MANAGE')";
    private static final String FILE_PART = "file";
    private static final byte[] CONTENT = {1, 2, 3};
    private static final long AUTH_VERSION = 1L;
    private static final String FIRST_NAME = "Ada";
    private static final String LAST_NAME = "Okafor";
    private static final String EMAIL = "ada@example.com";

    private final BusinessService businessService = mock(BusinessService.class);
    private final BusinessLogoService businessLogoService = mock(BusinessLogoService.class);
    private final BusinessController businessController =
            new BusinessController(businessService, businessLogoService);

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final CrateoPrincipal principal = new CrateoPrincipal(userId, TenantId.of(businessId),
            Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL);

    /**
     * Verifies {@code GET} reads the token's business and answers {@code 200} with its settings and logo link.
     */
    @Test
    void getsTheSettings() {
        StoredBusinessSettings stored = StoredBusinessSettings.of(businessId, SETTINGS, VERSION, Ids.newId());
        when(businessService.getSettings(businessId)).thenReturn(stored);
        when(businessLogoService.logoUrl(stored)).thenReturn(LOGO_URL);

        ResponseEntity<ApiResult<BusinessSettingsRes>> response = businessController.get(principal);

        assertOk(stored, response);
    }

    /**
     * Verifies {@code PUT} saves the body's settings for the token's business at the body's version, by the signed-in
     * user, and answers {@code 200} with the saved settings.
     */
    @Test
    void updatesTheSettings() {
        BusinessSettingsReq body = settingsReq();
        StoredBusinessSettings saved = StoredBusinessSettings.of(businessId, SETTINGS, VERSION + 1, null);
        when(businessService.updateSettings(new BusinessSettingsChange(businessId, VERSION, userId, SETTINGS)))
                .thenReturn(saved);
        when(businessLogoService.logoUrl(saved)).thenReturn(null);

        ResponseEntity<ApiResult<BusinessSettingsRes>> response = businessController.update(principal, body);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(BusinessSettingsRes.from(saved, null)));
    }

    /**
     * Verifies {@code PUT /logo} uploads the file's bytes for the token's business at the body's version, by the
     * signed-in user, and answers {@code 200} with the new logo's link.
     *
     * @throws IOException never, the file is in memory
     */
    @Test
    void replacesTheLogo() throws IOException {
        BusinessLogoReq body = new BusinessLogoReq(VERSION, new MockMultipartFile(FILE_PART, CONTENT));
        StoredBusinessSettings saved = StoredBusinessSettings.of(businessId, SETTINGS, VERSION + 1, Ids.newId());
        when(businessLogoService.replaceLogo(new BusinessLogoEdit(businessId, VERSION, userId), CONTENT))
                .thenReturn(saved);
        when(businessLogoService.logoUrl(saved)).thenReturn(LOGO_URL);

        ResponseEntity<ApiResult<BusinessSettingsRes>> response = businessController.replaceLogo(principal, body);

        assertOk(saved, response);
    }

    /**
     * Verifies {@code DELETE /logo} removes the token's business's logo at the query's version, by the signed-in
     * user, and answers {@code 200} with the settings.
     */
    @Test
    void removesTheLogo() {
        BusinessVersionReq query = new BusinessVersionReq();
        query.setVersion(VERSION);
        StoredBusinessSettings saved = StoredBusinessSettings.of(businessId, SETTINGS, VERSION + 1, null);
        when(businessLogoService.removeLogo(new BusinessLogoEdit(businessId, VERSION, userId))).thenReturn(saved);

        ResponseEntity<ApiResult<BusinessSettingsRes>> response = businessController.removeLogo(principal, query);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(BusinessSettingsRes.from(saved, null)));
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
        assertRequiresBusinessManage(
                BusinessController.class.getMethod(UPDATE, CrateoPrincipal.class, BusinessSettingsReq.class));
    }

    /**
     * Verifies {@code PUT /logo} is guarded by the {@code authz} bean's {@code BUSINESS_MANAGE} check.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void replaceLogoRequiresBusinessManage() throws NoSuchMethodException {
        assertRequiresBusinessManage(
                BusinessController.class.getMethod(REPLACE_LOGO, CrateoPrincipal.class, BusinessLogoReq.class));
    }

    /**
     * Verifies {@code DELETE /logo} is guarded by the {@code authz} bean's {@code BUSINESS_MANAGE} check.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void removeLogoRequiresBusinessManage() throws NoSuchMethodException {
        assertRequiresBusinessManage(
                BusinessController.class.getMethod(REMOVE_LOGO, CrateoPrincipal.class, BusinessVersionReq.class));
    }

    /**
     * Asserts {@code response} is {@code 200} with {@code stored} and {@code LOGO_URL}.
     *
     * @param stored   the settings expected in it
     * @param response the controller's answer
     */
    private static void assertOk(
            StoredBusinessSettings stored,
            ResponseEntity<ApiResult<BusinessSettingsRes>> response
    ) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(BusinessSettingsRes.from(stored, LOGO_URL)));
    }

    /**
     * Asserts {@code method} is guarded by {@code BUSINESS_MANAGE_CHECK}.
     *
     * @param method the controller method
     */
    private static void assertRequiresBusinessManage(Method method) {
        assertThat(method.getAnnotation(PreAuthorize.class).value()).isEqualTo(BUSINESS_MANAGE_CHECK);
    }
}
