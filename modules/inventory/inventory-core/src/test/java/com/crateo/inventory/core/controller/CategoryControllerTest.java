package com.crateo.inventory.core.controller;

import static com.crateo.inventory.core.InventoryTestFixtures.CATEGORY_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.category;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.inventory.core.dto.request.StatusReq;
import com.crateo.inventory.core.dto.request.category.CategoryPageReq;
import com.crateo.inventory.core.dto.request.category.CategoryReq;
import com.crateo.inventory.core.dto.request.category.CategoryUpdateReq;
import com.crateo.inventory.core.dto.response.category.CategoryRes;
import com.crateo.inventory.core.model.category.CategoryEdit;
import com.crateo.inventory.core.model.category.CategoryListQuery;
import com.crateo.inventory.core.model.category.CategoryStatusChange;
import com.crateo.inventory.core.model.category.NewCategory;
import com.crateo.inventory.core.model.category.StoredCategory;
import com.crateo.inventory.core.service.category.CategoryService;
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
 * Unit tests for {@code CategoryController} called directly, with its service mocked: every endpoint works on the
 * token's business, changes name the signed-in user, listing asks for {@code PRODUCT_VIEW} and changes for
 * {@code PRODUCT_EDIT}.
 */
class CategoryControllerTest {

    private static final String LIST = "list";
    private static final String CREATE = "create";
    private static final String UPDATE = "update";
    private static final String CHANGE_STATUS = "changeStatus";
    private static final String PRODUCT_VIEW_CHECK = "@authz.can('PRODUCT_VIEW')";
    private static final String PRODUCT_EDIT_CHECK = "@authz.can('PRODUCT_EDIT')";
    private static final String NEXT_CURSOR = "next";
    private static final long AUTH_VERSION = 1L;
    private static final String FIRST_NAME = "Ada";
    private static final String LAST_NAME = "Okafor";
    private static final String EMAIL = "ada@example.com";

    private final CategoryService categoryService = mock(CategoryService.class);
    private final CategoryController categoryController = new CategoryController(categoryService);

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID categoryId = Ids.newId();
    private final StoredCategory stored = StoredCategory.from(category(businessId));
    private final CrateoPrincipal principal = new CrateoPrincipal(userId, TenantId.of(businessId),
            Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL);

    /**
     * Verifies {@code GET} passes the filter and page to the service and answers {@code 200} with the page.
     */
    @Test
    void listsTheCategories() {
        CategoryPageReq query = new CategoryPageReq();
        query.setActive(true);
        CursorPage<StoredCategory> page = CursorPage.of(List.of(stored), NEXT_CURSOR);
        when(categoryService.list(new CategoryListQuery(true, CursorPageRequest.first()))).thenReturn(page);

        ResponseEntity<ApiPage<CategoryRes>> response = categoryController.list(query);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiPage.of(page, CategoryRes::from));
    }

    /**
     * Verifies {@code POST} creates the category for the token's business, by the signed-in user, and answers
     * {@code 201} with it.
     */
    @Test
    void createsACategory() {
        when(categoryService.create(new NewCategory(businessId, userId, CATEGORY_NAME))).thenReturn(stored);

        ResponseEntity<ApiResult<CategoryRes>> response =
                categoryController.create(principal, new CategoryReq(CATEGORY_NAME));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(CategoryRes.from(stored)));
    }

    /**
     * Verifies {@code PATCH /{categoryId}} renames at the body's version, by the signed-in user, and answers
     * {@code 200} with the category.
     */
    @Test
    void updatesACategory() {
        when(categoryService.update(new CategoryEdit(categoryId, VERSION, userId, CATEGORY_NAME))).thenReturn(stored);

        ResponseEntity<ApiResult<CategoryRes>> response =
                categoryController.update(principal, categoryId, new CategoryUpdateReq(VERSION, CATEGORY_NAME));

        assertOk(response);
    }

    /**
     * Verifies {@code PATCH /{categoryId}/status} sets the body's state at its version, by the signed-in user, and
     * answers {@code 200} with the category.
     */
    @Test
    void changesTheStatus() {
        when(categoryService.changeStatus(new CategoryStatusChange(categoryId, VERSION, userId, false)))
                .thenReturn(stored);

        ResponseEntity<ApiResult<CategoryRes>> response =
                categoryController.changeStatus(principal, categoryId, new StatusReq(VERSION, false));

        assertOk(response);
    }

    /**
     * Verifies {@code GET} is guarded by the {@code authz} bean's {@code PRODUCT_VIEW} check.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void listRequiresProductView() throws NoSuchMethodException {
        assertThat(guardOf(CategoryController.class.getMethod(LIST, CategoryPageReq.class)))
                .isEqualTo(PRODUCT_VIEW_CHECK)
                .contains(Permission.PRODUCT_VIEW.name());
    }

    /**
     * Verifies every change is guarded by the {@code authz} bean's {@code PRODUCT_EDIT} check.
     *
     * @throws NoSuchMethodException if a method is renamed
     */
    @Test
    void changesRequireProductEdit() throws NoSuchMethodException {
        assertThat(guardOf(CategoryController.class.getMethod(CREATE, CrateoPrincipal.class, CategoryReq.class)))
                .isEqualTo(PRODUCT_EDIT_CHECK)
                .contains(Permission.PRODUCT_EDIT.name());
        assertThat(guardOf(CategoryController.class.getMethod(UPDATE, CrateoPrincipal.class, UUID.class,
                CategoryUpdateReq.class))).isEqualTo(PRODUCT_EDIT_CHECK);
        assertThat(guardOf(CategoryController.class.getMethod(CHANGE_STATUS, CrateoPrincipal.class, UUID.class,
                StatusReq.class))).isEqualTo(PRODUCT_EDIT_CHECK);
    }

    /**
     * Asserts {@code response} is {@code 200} with {@code stored}.
     *
     * @param response the controller's answer
     */
    private void assertOk(ResponseEntity<ApiResult<CategoryRes>> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(CategoryRes.from(stored)));
    }

    /**
     * Returns the {@code PreAuthorize} expression on {@code method}.
     *
     * @param method the controller method
     * @return the expression
     */
    private static String guardOf(Method method) {
        return method.getAnnotation(PreAuthorize.class).value();
    }
}
