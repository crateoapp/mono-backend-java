package com.crateo.inventory.core.controller;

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
 * The business's product categories: listed for users allowed {@code PRODUCT_VIEW}, changed by those allowed
 * {@code PRODUCT_EDIT}. The request runs in the business's {@code TenantContext} scope, set from the access token, so
 * another business's category answers {@code 404}.
 */
@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

    private final CategoryService categoryService;

    /**
     * Creates the controller.
     *
     * @param categoryService creates, lists and changes categories
     */
    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    /**
     * Lists the business's categories a page at a time, by creation in {@code query.getSortDir()}'s direction.
     *
     * @param query the cursor, page size, direction and optional filter
     * @return {@code 200} with the page
     */
    @GetMapping
    @PreAuthorize("@authz.can('PRODUCT_VIEW')")
    public ResponseEntity<ApiPage<CategoryRes>> list(@Valid @ModelAttribute CategoryPageReq query) {
        CursorPage<StoredCategory> page = categoryService.list(new CategoryListQuery(query.getActive(),
                query.pageRequest()));
        return ResponseEntity.ok(ApiPage.of(page, CategoryRes::from));
    }

    /**
     * Adds an active category to the business.
     *
     * @param principal the signed-in user and their business
     * @param body      the name
     * @return {@code 201} with the new category
     */
    @PostMapping
    @PreAuthorize("@authz.can('PRODUCT_EDIT')")
    public ResponseEntity<ApiResult<CategoryRes>> create(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @Valid @RequestBody CategoryReq body
    ) {
        StoredCategory created = categoryService.create(new NewCategory(principal.tenant().value(),
                principal.userId(), body.name()));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResult.of(CategoryRes.from(created)));
    }

    /**
     * Renames category {@code categoryId}, if it is still at {@code body.version()}.
     *
     * @param principal  the signed-in user
     * @param categoryId the category
     * @param body       the version read and the name
     * @return {@code 200} with the category at its new version
     */
    @PatchMapping("/{categoryId}")
    @PreAuthorize("@authz.can('PRODUCT_EDIT')")
    public ResponseEntity<ApiResult<CategoryRes>> update(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID categoryId,
            @Valid @RequestBody CategoryUpdateReq body
    ) {
        StoredCategory saved = categoryService.update(new CategoryEdit(categoryId, body.version(), principal.userId(),
                body.name()));
        return ResponseEntity.ok(ApiResult.of(CategoryRes.from(saved)));
    }

    /**
     * Deactivates or reactivates category {@code categoryId}, if it is still at {@code body.version()}.
     *
     * @param principal  the signed-in user
     * @param categoryId the category
     * @param body       the version read and the new state
     * @return {@code 200} with the category, at its new version if it changed
     */
    @PatchMapping("/{categoryId}/status")
    @PreAuthorize("@authz.can('PRODUCT_EDIT')")
    public ResponseEntity<ApiResult<CategoryRes>> changeStatus(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID categoryId,
            @Valid @RequestBody StatusReq body
    ) {
        StoredCategory saved = categoryService.changeStatus(new CategoryStatusChange(categoryId, body.version(),
                principal.userId(), body.active()));
        return ResponseEntity.ok(ApiResult.of(CategoryRes.from(saved)));
    }
}
