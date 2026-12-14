package com.crateo.inventory.core.controller;

import static com.crateo.inventory.core.constant.product.ProductConstants.BASE_UNIT_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_COST_NOT_ALLOWED;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;

import com.crateo.inventory.core.dto.request.StatusReq;
import com.crateo.inventory.core.dto.request.product.ProductPageReq;
import com.crateo.inventory.core.dto.request.product.ProductReq;
import com.crateo.inventory.core.dto.request.product.ProductUpdateReq;
import com.crateo.inventory.core.dto.request.product.UnitReq;
import com.crateo.inventory.core.dto.request.product.UnitUpdateReq;
import com.crateo.inventory.core.dto.response.product.ProductRes;
import com.crateo.inventory.core.model.product.NewPackUnit;
import com.crateo.inventory.core.model.product.NewProduct;
import com.crateo.inventory.core.model.product.NewUnit;
import com.crateo.inventory.core.model.product.ProductDetails;
import com.crateo.inventory.core.model.product.ProductEdit;
import com.crateo.inventory.core.model.product.ProductListQuery;
import com.crateo.inventory.core.model.product.ProductStatusChange;
import com.crateo.inventory.core.model.product.StoredProduct;
import com.crateo.inventory.core.model.product.UnitEdit;
import com.crateo.inventory.core.model.product.UnitStatusChange;
import com.crateo.inventory.core.service.product.ProductService;
import com.crateo.inventory.core.service.product.ProductUnitService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.response.ApiPage;
import com.crateo.platform.contracts.response.ApiResult;
import com.crateo.platform.contracts.security.Permission;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import com.crateo.platform.security.authorization.Authz;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.apache.commons.collections4.CollectionUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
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
 * The business's products with their units: read by users allowed {@code PRODUCT_VIEW}, changed by those allowed
 * {@code PRODUCT_EDIT}, units included. Costs are shown and set only by users allowed {@code COST_VIEW}. The request
 * runs in the business's {@code TenantContext} scope, set from the access token, so another business's product
 * answers {@code 404}.
 */
@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ProductService productService;
    private final ProductUnitService productUnitService;
    private final ObjectProvider<Authz> authz;

    /**
     * Creates the controller.
     *
     * @param productService     creates, reads, lists and changes products
     * @param productUnitService adds and changes the units of an existing product
     * @param authz              tells whether the signed-in user may see costs; registered only in a servlet web
     *                           application, so it is looked up per request
     */
    public ProductController(
            ProductService productService,
            ProductUnitService productUnitService,
            ObjectProvider<Authz> authz
    ) {
        this.productService = productService;
        this.productUnitService = productUnitService;
        this.authz = authz;
    }

    /**
     * Lists the business's products with their units a page at a time, by creation in {@code query.getSortDir()}'s
     * direction.
     *
     * @param query the cursor, page size, direction and optional filters
     * @return {@code 200} with the page
     */
    @GetMapping
    @PreAuthorize("@authz.can('PRODUCT_VIEW')")
    public ResponseEntity<ApiPage<ProductRes>> list(@Valid @ModelAttribute ProductPageReq query) {
        CursorPage<StoredProduct> page = productService.list(new ProductListQuery(query.getActive(),
                query.getCategoryId(), query.getSku(), query.getBarcode(), query.pageRequest()));
        boolean showCost = costVisible();
        return ResponseEntity.ok(ApiPage.of(page, stored -> ProductRes.from(stored, showCost)));
    }

    /**
     * Returns product {@code productId} with its units.
     *
     * @param productId the product
     * @return {@code 200} with the product
     */
    @GetMapping("/{productId}")
    @PreAuthorize("@authz.can('PRODUCT_VIEW')")
    public ResponseEntity<ApiResult<ProductRes>> get(@PathVariable UUID productId) {
        StoredProduct stored = productService.get(productId);
        return ResponseEntity.ok(ApiResult.of(ProductRes.from(stored, costVisible())));
    }

    /**
     * Adds an active product with its base unit and pack units to the business.
     *
     * @param principal the signed-in user and their business
     * @param body      the details, cost and units
     * @return {@code 201} with the new product
     * @throws CrateoException with {@code COMMON_FORBIDDEN} when a cost is sent without {@code COST_VIEW}
     */
    @PostMapping
    @PreAuthorize("@authz.can('PRODUCT_EDIT')")
    public ResponseEntity<ApiResult<ProductRes>> create(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @Valid @RequestBody ProductReq body
    ) {
        boolean showCost = costAllowed(body.costPrice());
        StoredProduct created = productService.create(newProduct(principal, body));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResult.of(ProductRes.from(created, showCost)));
    }

    /**
     * Replaces product {@code productId}'s details and, when sent, its cost, if it is still at
     * {@code body.version()}.
     *
     * @param principal the signed-in user
     * @param productId the product
     * @param body      the version read, the details and the cost
     * @return {@code 200} with the product at its new version
     * @throws CrateoException with {@code COMMON_FORBIDDEN} when a cost is sent without {@code COST_VIEW}
     */
    @PatchMapping("/{productId}")
    @PreAuthorize("@authz.can('PRODUCT_EDIT')")
    public ResponseEntity<ApiResult<ProductRes>> update(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID productId,
            @Valid @RequestBody ProductUpdateReq body
    ) {
        boolean showCost = costAllowed(body.costPrice());
        ProductDetails details = new ProductDetails(body.sku(), body.name(), body.categoryId(), body.barcode(),
                body.vatClass(), body.reorderPoint());
        StoredProduct saved = productService.update(new ProductEdit(productId, body.version(), principal.userId(),
                details, body.costPrice()));
        return ResponseEntity.ok(ApiResult.of(ProductRes.from(saved, showCost)));
    }

    /**
     * Deactivates or reactivates product {@code productId}, if it is still at {@code body.version()}.
     *
     * @param principal the signed-in user
     * @param productId the product
     * @param body      the version read and the new state
     * @return {@code 200} with the product, at its new version if it changed
     */
    @PatchMapping("/{productId}/status")
    @PreAuthorize("@authz.can('PRODUCT_EDIT')")
    public ResponseEntity<ApiResult<ProductRes>> changeStatus(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID productId,
            @Valid @RequestBody StatusReq body
    ) {
        StoredProduct saved = productService.changeStatus(new ProductStatusChange(productId, body.version(),
                principal.userId(), body.active()));
        return ResponseEntity.ok(ApiResult.of(ProductRes.from(saved, costVisible())));
    }

    /**
     * Adds an active pack unit to product {@code productId}, if it is still at {@code body.version()}.
     *
     * @param principal the signed-in user
     * @param productId the product
     * @param body      the version read and the unit
     * @return {@code 201} with the product at its new version
     */
    @PostMapping("/{productId}/units")
    @PreAuthorize("@authz.can('PRODUCT_EDIT')")
    public ResponseEntity<ApiResult<ProductRes>> addUnit(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID productId,
            @Valid @RequestBody UnitReq body
    ) {
        NewUnit unit = new NewUnit(body.name(), body.baseQty(), body.sellPrice());
        StoredProduct saved = productUnitService.addUnit(new NewPackUnit(productId, body.version(),
                principal.userId(), unit));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResult.of(ProductRes.from(saved, costVisible())));
    }

    /**
     * Sets the name and selling price of unit {@code unitId} of product {@code productId}, if the product is still at
     * {@code body.version()}.
     *
     * @param principal the signed-in user
     * @param productId the product
     * @param unitId    the unit
     * @param body      the version read, the name and the price
     * @return {@code 200} with the product, at its new version if it changed
     */
    @PatchMapping("/{productId}/units/{unitId}")
    @PreAuthorize("@authz.can('PRODUCT_EDIT')")
    public ResponseEntity<ApiResult<ProductRes>> updateUnit(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID productId,
            @PathVariable UUID unitId,
            @Valid @RequestBody UnitUpdateReq body
    ) {
        StoredProduct saved = productUnitService.updateUnit(new UnitEdit(productId, unitId, body.version(),
                principal.userId(), body.name(), body.sellPrice()));
        return ResponseEntity.ok(ApiResult.of(ProductRes.from(saved, costVisible())));
    }

    /**
     * Deactivates or reactivates unit {@code unitId} of product {@code productId}, if the product is still at
     * {@code body.version()}.
     *
     * @param principal the signed-in user
     * @param productId the product
     * @param unitId    the unit
     * @param body      the version read and the new state
     * @return {@code 200} with the product, at its new version if it changed
     */
    @PatchMapping("/{productId}/units/{unitId}/status")
    @PreAuthorize("@authz.can('PRODUCT_EDIT')")
    public ResponseEntity<ApiResult<ProductRes>> changeUnitStatus(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID productId,
            @PathVariable UUID unitId,
            @Valid @RequestBody StatusReq body
    ) {
        StoredProduct saved = productUnitService.changeUnitStatus(new UnitStatusChange(productId, unitId,
                body.version(), principal.userId(), body.active()));
        return ResponseEntity.ok(ApiResult.of(ProductRes.from(saved, costVisible())));
    }

    /**
     * Builds the product {@code body} describes, for the signed-in user's business: a missing reorder point is 0, the
     * base unit holds 1, and missing pack units are none.
     *
     * @param principal the signed-in user and their business
     * @param body      the request body
     * @return the product to create
     */
    private static NewProduct newProduct(CrateoPrincipal principal, ProductReq body) {
        ProductDetails details = new ProductDetails(body.sku(), body.name(), body.categoryId(), body.barcode(),
                body.vatClass(), Objects.requireNonNullElse(body.reorderPoint(), MIN_AMOUNT));
        NewUnit baseUnit = new NewUnit(body.baseUnit().name(), BASE_UNIT_QTY, body.baseUnit().sellPrice());
        List<NewUnit> packUnits = CollectionUtils.emptyIfNull(body.packUnits()).stream()
                .map(packUnit -> new NewUnit(packUnit.name(), packUnit.baseQty(), packUnit.sellPrice()))
                .toList();
        return new NewProduct(principal.tenant().value(), principal.userId(), details, body.costPrice(), baseUnit,
                packUnits);
    }

    /**
     * Tells whether the signed-in user may see costs, refusing a {@code costPrice} from one who may not.
     *
     * @param costPrice the cost sent, or {@code null} for none
     * @return {@code true} when the user holds {@code COST_VIEW}
     * @throws CrateoException with {@code COMMON_FORBIDDEN} when a cost is sent without {@code COST_VIEW}
     */
    private boolean costAllowed(@Nullable Long costPrice) {
        boolean allowed = costVisible();
        if (!allowed && Objects.nonNull(costPrice)) {
            throw new CrateoException(CommonErrorCode.FORBIDDEN, DETAIL_COST_NOT_ALLOWED);
        }
        return allowed;
    }

    /**
     * Tells whether the signed-in user holds {@code COST_VIEW}.
     *
     * @return {@code true} when they may see and set costs
     */
    private boolean costVisible() {
        return authz.getObject().can(Permission.COST_VIEW);
    }
}
