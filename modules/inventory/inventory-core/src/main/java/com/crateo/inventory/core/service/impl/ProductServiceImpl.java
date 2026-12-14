package com.crateo.inventory.core.service.impl;

import static com.crateo.inventory.core.constant.CategoryConstants.DETAIL_CATEGORY_NOT_ACTIVE;
import static com.crateo.inventory.core.constant.ProductConstants.DETAIL_BARCODE_TAKEN;
import static com.crateo.inventory.core.constant.ProductConstants.DETAIL_PRODUCT_CHANGED;
import static com.crateo.inventory.core.constant.ProductConstants.DETAIL_PRODUCT_NOT_FOUND;
import static com.crateo.inventory.core.constant.ProductConstants.DETAIL_SKU_TAKEN;
import static com.crateo.inventory.core.constant.ProductConstants.MIN_AMOUNT;
import static com.crateo.inventory.core.constant.ProductConstants.UX_PRODUCT_BUSINESS_BARCODE;
import static com.crateo.inventory.core.constant.ProductConstants.UX_PRODUCT_BUSINESS_SKU;
import static com.crateo.platform.contracts.money.MoneyConstants.DEFAULT_CURRENCY;

import com.crateo.inventory.core.config.InventoryTransactional;
import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.entity.ProductPriceChange;
import com.crateo.inventory.core.model.NewProduct;
import com.crateo.inventory.core.model.NewUnit;
import com.crateo.inventory.core.model.PriceChange;
import com.crateo.inventory.core.model.ProductDetails;
import com.crateo.inventory.core.model.ProductEdit;
import com.crateo.inventory.core.model.ProductIdView;
import com.crateo.inventory.core.model.ProductListQuery;
import com.crateo.inventory.core.model.ProductStatusChange;
import com.crateo.inventory.core.model.StoredProduct;
import com.crateo.inventory.core.repo.CategoryRepo;
import com.crateo.inventory.core.repo.ProductPriceChangeRepo;
import com.crateo.inventory.core.repo.ProductRepo;
import com.crateo.inventory.core.repo.specs.ProductSpecs;
import com.crateo.inventory.core.service.ProductService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.core.persistence.ConstraintNames;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.IdRange;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

/**
 * {@code ProductService} over {@code ProductRepo}, {@code CategoryRepo} and {@code ProductPriceChangeRepo}. A create
 * checks the category (one query, only when one is given) and inserts the product and its units in one flush; a
 * change loads the product with its units (one query), checks a new category, and flushes the update with any price
 * change row. A clash on the SKU or barcode index or a concurrent change surfaces inside the method as a {@code 409}.
 */
@Service
public class ProductServiceImpl implements ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductServiceImpl.class);

    private final Clock clock;
    private final ProductRepo productRepo;
    private final CategoryRepo categoryRepo;
    private final ProductPriceChangeRepo productPriceChangeRepo;

    /**
     * Creates the service.
     *
     * @param clock                  the clock for creation and change times
     * @param productRepo            the product store
     * @param categoryRepo           the category store, to check a product's category
     * @param productPriceChangeRepo the price history
     */
    public ProductServiceImpl(
            Clock clock,
            ProductRepo productRepo,
            CategoryRepo categoryRepo,
            ProductPriceChangeRepo productPriceChangeRepo
    ) {
        this.clock = clock;
        this.productRepo = productRepo;
        this.categoryRepo = categoryRepo;
        this.productPriceChangeRepo = productPriceChangeRepo;
    }

    @Override
    @InventoryTransactional
    public StoredProduct create(NewProduct newProduct) {
        ProductDetails details = newProduct.details().normalized();
        requireActiveCategory(details.categoryId());
        UUID productId = Ids.newId();
        long costPrice = Objects.requireNonNullElse(newProduct.costPrice(), MIN_AMOUNT);
        Product product = new Product(productId, clock.instant(), newProduct.createdBy(), newProduct.businessId(),
                DEFAULT_CURRENCY, details, costPrice);
        product.addUnit(Ids.newId(), newProduct.baseUnit().normalized());
        for (NewUnit packUnit : newProduct.packUnits()) {
            product.addUnit(Ids.newId(), packUnit.normalized());
        }
        try {
            productRepo.saveAndFlush(product);
        } catch (DataIntegrityViolationException e) {
            throw clash(details, e);
        }
        log.info("Created product {} ({}) with {} units for business {} by user {}", productId, details.name(),
                product.getUnits().size(), newProduct.businessId(), newProduct.createdBy());
        return StoredProduct.from(product);
    }

    @Override
    @InventoryTransactional(readOnly = true)
    public StoredProduct get(UUID productId) {
        Product product = productRepo.findWithUnitsById(productId).orElseThrow(() -> notFound(productId));
        return StoredProduct.from(product);
    }

    @Override
    @InventoryTransactional(readOnly = true)
    public CursorPage<StoredProduct> list(ProductListQuery query) {
        CursorPageRequest pageRequest = query.pageRequest();
        IdRange range = IdCursors.bounds(pageRequest);
        Specification<Product> filter = ProductSpecs.page(range, query.normalized());
        List<UUID> fetchedIds = productRepo.findBy(filter, page -> page.as(ProductIdView.class)
                        .sortBy(IdCursors.sort(pageRequest))
                        .limit(pageRequest.fetchSize())
                        .all())
                .stream()
                .map(ProductIdView::getId)
                .toList();
        CursorPage<UUID> ids = IdCursors.page(fetchedIds, pageRequest, Function.identity());
        return CursorPage.of(loadInOrder(ids.items()), ids.nextCursor());
    }

    /**
     * Loads the products of {@code ids} with their units in one query and returns them in the order of {@code ids},
     * skipping any no longer there. O(n) in the products and their units.
     *
     * @param ids the page's product IDs, in page order
     * @return the products, in page order; empty when {@code ids} is
     */
    private List<StoredProduct> loadInOrder(List<UUID> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return List.of();
        }
        Map<UUID, Product> byId = productRepo.findWithUnits(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        return ids.stream()
                .flatMap(id -> Optional.ofNullable(byId.get(id)).stream())
                .map(StoredProduct::from)
                .toList();
    }

    @Override
    @InventoryTransactional
    public StoredProduct update(ProductEdit edit) {
        Product product = currentAt(edit.productId(), edit.version());
        ProductDetails details = edit.details().normalized();
        if (!Objects.equals(details.categoryId(), product.getCategoryId())) {
            requireActiveCategory(details.categoryId());
        }
        Instant now = clock.instant();
        product.changeDetails(details, edit.updatedBy(), now);
        changeCost(product, edit, now);
        try {
            productRepo.flush();
        } catch (DataIntegrityViolationException e) {
            throw clash(details, e);
        } catch (OptimisticLockingFailureException e) {
            throw changed(edit.productId(), edit.version(), e);
        }
        log.info("Saved product {} ({}) as version {} by user {}", edit.productId(), details.name(),
                product.getVersion(), edit.updatedBy());
        return StoredProduct.from(product);
    }

    @Override
    @InventoryTransactional
    public StoredProduct changeStatus(ProductStatusChange change) {
        UUID productId = change.productId();
        Product product = currentAt(productId, change.version());
        if (product.isActive() == change.active()) {
            return StoredProduct.from(product);
        }
        product.changeActive(change.active(), change.updatedBy(), clock.instant());
        try {
            productRepo.flush();
        } catch (OptimisticLockingFailureException e) {
            throw changed(productId, change.version(), e);
        }
        log.info("Set product {} ({}) active={} as version {} by user {}", productId, product.getName(),
                change.active(), product.getVersion(), change.updatedBy());
        return StoredProduct.from(product);
    }

    /**
     * Sets {@code product}'s cost to {@code edit.costPrice()} and records the change in the price history, when a
     * cost is given and differs from the current one. The row is inserted with the product's flush.
     *
     * @param product the product being edited
     * @param edit    the edit
     * @param now     the change time
     */
    private void changeCost(Product product, ProductEdit edit, Instant now) {
        Long costPrice = edit.costPrice();
        BigDecimal oldCost = product.getAvgCost();
        if (Objects.isNull(costPrice) || BigDecimal.valueOf(costPrice).compareTo(oldCost) == 0) {
            return;
        }
        product.changeCost(costPrice, edit.updatedBy(), now);
        PriceChange costChange = new PriceChange(product.getId(), null, oldCost, product.getAvgCost());
        productPriceChangeRepo.save(new ProductPriceChange(Ids.newId(), now, edit.updatedBy(),
                product.getBusinessId(), costChange));
        log.info("Changed the cost of product {} ({}) by user {}", product.getId(), product.getName(),
                edit.updatedBy());
    }

    /**
     * Checks {@code categoryId}, when given, is an active category of the current tenant.
     *
     * @param categoryId the category, or {@code null} for none
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when it is missing or inactive
     */
    private void requireActiveCategory(@Nullable UUID categoryId) {
        if (Objects.nonNull(categoryId) && !categoryRepo.existsActive(categoryId)) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED,
                    String.format(DETAIL_CATEGORY_NOT_ACTIVE, categoryId));
        }
    }

    /**
     * Loads product {@code productId} of the current tenant with its units and checks it is still at
     * {@code version}.
     *
     * @param productId the product
     * @param version   the version the caller read
     * @return the product
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when there is no such product; with
     *                         {@code COMMON_CONFLICT} when it is at another version
     */
    private Product currentAt(UUID productId, long version) {
        Product product = productRepo.findWithUnitsById(productId).orElseThrow(() -> notFound(productId));
        if (product.getVersion() != version) {
            throw changed(productId, version, null);
        }
        return product;
    }

    /**
     * Turns a unique-index violation on the SKU or barcode into {@code COMMON_CONFLICT} naming the value; any other
     * violation is returned as it is, to be thrown on.
     *
     * @param details the normalized details being saved
     * @param e       the violation
     * @return the error to throw
     */
    private static RuntimeException clash(ProductDetails details, DataIntegrityViolationException e) {
        String constraint = ConstraintNames.of(e).orElse(StringUtils.EMPTY);
        if (Strings.CI.endsWith(constraint, UX_PRODUCT_BUSINESS_SKU)) {
            return new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_SKU_TAKEN, details.sku()), e);
        }
        if (Strings.CI.endsWith(constraint, UX_PRODUCT_BUSINESS_BARCODE)) {
            return new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_BARCODE_TAKEN,
                    details.barcode()), e);
        }
        return e;
    }

    /**
     * Builds the {@code COMMON_NOT_FOUND} error for {@code productId}.
     *
     * @param productId the product
     * @return the error
     */
    private static CrateoException notFound(UUID productId) {
        return new CrateoException(CommonErrorCode.NOT_FOUND, String.format(DETAIL_PRODUCT_NOT_FOUND, productId));
    }

    /**
     * Builds the {@code COMMON_CONFLICT} error for a product changed since {@code version}.
     *
     * @param productId the product
     * @param version   the version the caller read
     * @param cause     the optimistic-lock failure, or {@code null} when the version was compared directly
     * @return the error
     */
    private static CrateoException changed(UUID productId, long version, @Nullable Throwable cause) {
        return new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_PRODUCT_CHANGED, productId,
                version), cause);
    }
}
