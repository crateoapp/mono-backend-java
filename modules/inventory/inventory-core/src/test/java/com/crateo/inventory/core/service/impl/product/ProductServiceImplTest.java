package com.crateo.inventory.core.service.impl.product;

import static com.crateo.inventory.core.InventoryTestFixtures.BARCODE;
import static com.crateo.inventory.core.InventoryTestFixtures.BASE_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.BASE_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.CLOCK;
import static com.crateo.inventory.core.InventoryTestFixtures.COST_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_QTY;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.PRODUCT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.REORDER_POINT;
import static com.crateo.inventory.core.InventoryTestFixtures.SKU;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.baseUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.packUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.productDetails;
import static com.crateo.inventory.core.constant.category.CategoryConstants.DETAIL_CATEGORY_NOT_ACTIVE;
import static com.crateo.inventory.core.constant.product.ProductConstants.BASE_UNIT_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.COST_SCALE;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_BARCODE_TAKEN;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PRODUCT_CHANGED;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PRODUCT_NOT_FOUND;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_SKU_TAKEN;
import static com.crateo.inventory.core.constant.product.ProductConstants.UX_PRODUCT_BUSINESS_BARCODE;
import static com.crateo.inventory.core.constant.product.ProductConstants.UX_PRODUCT_BUSINESS_SKU;
import static com.crateo.platform.contracts.money.MoneyConstants.DEFAULT_CURRENCY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.inventory.api.dto.query.ProductsQuery;
import com.crateo.inventory.api.dto.result.FindProductsResult;
import com.crateo.inventory.core.InventoryTestFixtures;
import com.crateo.inventory.core.component.ProductLoader;
import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.entity.ProductPriceChange;
import com.crateo.inventory.core.entity.ProductUnit;
import com.crateo.platform.contracts.tax.VatClass;
import com.crateo.inventory.core.model.product.NewProduct;
import com.crateo.inventory.core.model.product.NewUnit;
import com.crateo.inventory.core.model.product.ProductDetails;
import com.crateo.inventory.core.model.product.ProductEdit;
import com.crateo.inventory.core.model.product.ProductIdView;
import com.crateo.inventory.core.model.product.ProductListQuery;
import com.crateo.inventory.core.model.product.ProductStatusChange;
import com.crateo.inventory.core.model.product.StoredProduct;
import com.crateo.inventory.core.repo.CategoryRepo;
import com.crateo.inventory.core.repo.ProductPriceChangeRepo;
import com.crateo.inventory.core.repo.ProductRepo;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.core.persistence.IdCursors;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor.SpecificationFluentQuery;

/**
 * Unit tests for {@code ProductServiceImpl}: creating a product with its units, getting, listing in two queries,
 * editing with the cost history, and (de)activating, with their category, {@code NOT_FOUND} and {@code CONFLICT}
 * cases.
 */
class ProductServiceImplTest {

    private static final int PAGE_SIZE = 2;
    private static final long STALE_VERSION = VERSION + 1;
    private static final long NEW_COST_PRICE = 27_500L;
    private static final String UNNORMALIZED_SKU = "  COKE-35CL ";
    private static final String UNNORMALIZED_NAME = " Coca-Cola \t 35cl ";
    private static final String SPACED_BARCODE = " 5449 0000 00996 ";
    private static final String UNNORMALIZED_PACK_NAME = " Crate  ";
    private static final String NEW_SKU = "FANTA-50CL";
    private static final String NEW_NAME = "Fanta 50cl";
    private static final String TABLE_PREFIX = "product.";
    private static final String OTHER_CONSTRAINT = "fk_product_category";
    private static final String VIOLATION = "Duplicate entry";
    private static final String MYSQL_DUPLICATE_KEY = "Duplicate entry '%s' for key '%s'";
    private static final String SQL_STATE_CONSTRAINT = "23000";
    private static final int MYSQL_DUPLICATE_KEY_CODE = 1062;
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID USER_ID = Ids.newId();
    private static final UUID PRODUCT_ID = Ids.newId();
    private static final UUID CATEGORY_ID = Ids.newId();
    private static final UUID OTHER_CATEGORY_ID = Ids.newId();

    private final ProductRepo productRepo = mock(ProductRepo.class);
    private final CategoryRepo categoryRepo = mock(CategoryRepo.class);
    private final ProductPriceChangeRepo productPriceChangeRepo = mock(ProductPriceChangeRepo.class);
    private final ProductServiceImpl productServiceImpl =
            new ProductServiceImpl(CLOCK, productRepo, categoryRepo, productPriceChangeRepo,
                    new ProductLoader(productRepo));

    /**
     * Verifies {@code create} checks the category, then saves and flushes the product with its details and unit
     * names normalized, a zero cost when none is given, and its units, and returns it.
     */
    @Test
    void createSavesTheProductWithItsUnits() {
        when(categoryRepo.existsActive(CATEGORY_ID)).thenReturn(true);
        ProductDetails details = new ProductDetails(UNNORMALIZED_SKU, UNNORMALIZED_NAME, CATEGORY_ID, SPACED_BARCODE,
                VatClass.STANDARD, REORDER_POINT);
        NewUnit packUnit = new NewUnit(UNNORMALIZED_PACK_NAME, PACK_QTY, null);

        StoredProduct created = productServiceImpl.create(newProduct(details, null, List.of(packUnit)));

        Product product = savedProduct();
        assertThat(product.getSku()).isEqualTo(SKU);
        assertThat(product.getName()).isEqualTo(PRODUCT_NAME);
        assertThat(product.getBarcode()).isEqualTo(BARCODE);
        assertThat(product.getCategoryId()).isEqualTo(CATEGORY_ID);
        assertThat(product.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(product.getCreatedBy()).isEqualTo(USER_ID);
        assertThat(product.getCreatedAt()).isEqualTo(NOW);
        assertThat(product.getCurrency()).isEqualTo(DEFAULT_CURRENCY.getCurrencyCode());
        assertThat(product.getAvgCost()).isEqualTo(BigDecimal.ZERO.setScale(COST_SCALE));
        assertThat(product.getUnits()).extracting(ProductUnit::getName).containsExactly(BASE_UNIT_NAME,
                PACK_UNIT_NAME);
        assertThat(created).isEqualTo(StoredProduct.from(product));
    }

    /**
     * Verifies {@code create} without a category checks none and keeps the cost given.
     */
    @Test
    void createWithoutCategoryKeepsTheCost() {
        productServiceImpl.create(newProduct(productDetails(), COST_PRICE, List.of()));

        verifyNoInteractions(categoryRepo);
        Product product = savedProduct();
        assertThat(product.getAvgCost()).isEqualTo(BigDecimal.valueOf(COST_PRICE).setScale(COST_SCALE));
        assertThat(product.getUnits()).extracting(ProductUnit::getBaseQty).containsExactly(BASE_UNIT_QTY);
    }

    /**
     * Verifies {@code create} in a missing or inactive category is {@code VALIDATION_FAILED} and saves nothing.
     */
    @Test
    void createRefusesAnInactiveCategory() {
        ProductDetails details = new ProductDetails(SKU, PRODUCT_NAME, CATEGORY_ID, null, VatClass.STANDARD,
                REORDER_POINT);

        Throwable thrown = catchThrowable(() -> productServiceImpl.create(newProduct(details, null, List.of())));

        assertFailure(thrown, CommonErrorCode.VALIDATION_FAILED, String.format(DETAIL_CATEGORY_NOT_ACTIVE,
                CATEGORY_ID));
        verify(productRepo, never()).saveAndFlush(any(Product.class));
    }

    /**
     * Verifies {@code create} turns a clash on the SKU index, reported with a table prefix in any case, into
     * {@code CONFLICT} naming the normalized SKU, keeping the cause.
     */
    @Test
    void createRefusesATakenSku() {
        DataIntegrityViolationException clash = violation(TABLE_PREFIX + UX_PRODUCT_BUSINESS_SKU.toUpperCase());
        when(productRepo.saveAndFlush(any(Product.class))).thenThrow(clash);
        ProductDetails details = new ProductDetails(UNNORMALIZED_SKU, PRODUCT_NAME, null, BARCODE, VatClass.STANDARD,
                REORDER_POINT);

        Throwable thrown = catchThrowable(() -> productServiceImpl.create(newProduct(details, null, List.of())));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_SKU_TAKEN, SKU));
        assertThat(thrown).hasCause(clash);
    }

    /**
     * Verifies {@code create} turns a clash on the barcode index into {@code CONFLICT} naming the normalized barcode.
     */
    @Test
    void createRefusesATakenBarcode() {
        DataIntegrityViolationException clash = violation(UX_PRODUCT_BUSINESS_BARCODE);
        when(productRepo.saveAndFlush(any(Product.class))).thenThrow(clash);
        ProductDetails details = new ProductDetails(SKU, PRODUCT_NAME, null, SPACED_BARCODE, VatClass.STANDARD,
                REORDER_POINT);

        Throwable thrown = catchThrowable(() -> productServiceImpl.create(newProduct(details, null, List.of())));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_BARCODE_TAKEN, BARCODE));
    }

    /**
     * Verifies {@code create} rethrows a violation of another constraint, or one naming no constraint, unchanged.
     */
    @Test
    void createRethrowsOtherViolations() {
        DataIntegrityViolationException other = violation(OTHER_CONSTRAINT);
        DataIntegrityViolationException unnamed = new DataIntegrityViolationException(VIOLATION,
                new SQLException(VIOLATION));
        DataIntegrityViolationException bare = new DataIntegrityViolationException(VIOLATION);
        when(productRepo.saveAndFlush(any(Product.class))).thenThrow(other, unnamed, bare);
        NewProduct newProduct = newProduct(productDetails(), null, List.of());

        assertThat(catchThrowable(() -> productServiceImpl.create(newProduct))).isSameAs(other);
        assertThat(catchThrowable(() -> productServiceImpl.create(newProduct))).isSameAs(unnamed);
        assertThat(catchThrowable(() -> productServiceImpl.create(newProduct))).isSameAs(bare);
    }

    /**
     * Verifies {@code get} returns the product with its units.
     */
    @Test
    void getReturnsTheProduct() {
        Product product = stubProduct();

        assertThat(productServiceImpl.get(PRODUCT_ID)).isEqualTo(StoredProduct.from(product));
    }

    /**
     * Verifies {@code get} of a product missing from the business is {@code NOT_FOUND}.
     */
    @Test
    void getOfMissingProductIsNotFound() {
        when(productRepo.findWithUnitsById(PRODUCT_ID)).thenReturn(Optional.empty());

        Throwable thrown = catchThrowable(() -> productServiceImpl.get(PRODUCT_ID));

        assertFailure(thrown, CommonErrorCode.NOT_FOUND, String.format(DETAIL_PRODUCT_NOT_FOUND, PRODUCT_ID));
    }

    /**
     * Verifies {@code list} reads one ID more than the page through the ID projection, sorted and limited, then loads
     * the page's products with their units in one query and returns them in page order with a next cursor.
     */
    @Test
    void listLoadsThePageInOrder() {
        CursorPageRequest pageRequest = CursorPageRequest.first(PAGE_SIZE);
        List<UUID> ids = List.of(Ids.newId(), Ids.newId(), Ids.newId());
        SpecificationFluentQuery<Object> fluentQuery = stubIdPage(ids);
        List<UUID> pageIds = ids.subList(0, PAGE_SIZE);
        Product first = product(pageIds.getFirst());
        Product second = product(pageIds.getLast());
        when(productRepo.findWithUnits(pageIds)).thenReturn(List.of(second, first));

        CursorPage<StoredProduct> page = productServiceImpl.list(query(pageRequest));

        verify(fluentQuery).as(ProductIdView.class);
        verify(fluentQuery).sortBy(IdCursors.sort(pageRequest));
        verify(fluentQuery).limit(pageRequest.fetchSize());
        assertThat(page.items()).containsExactly(StoredProduct.from(first), StoredProduct.from(second));
        assertThat(page.nextCursor()).isEqualTo(IdCursors.page(ids, pageRequest, Function.identity()).nextCursor());
    }

    /**
     * Verifies {@code list} leaves out a product the second query no longer finds.
     */
    @Test
    void listSkipsAProductNoLongerThere() {
        List<UUID> ids = List.of(Ids.newId(), Ids.newId());
        stubIdPage(ids);
        Product kept = product(ids.getLast());
        when(productRepo.findWithUnits(ids)).thenReturn(List.of(kept));

        CursorPage<StoredProduct> page = productServiceImpl.list(query(CursorPageRequest.first()));

        assertThat(page.items()).containsExactly(StoredProduct.from(kept));
        assertThat(page.nextCursor()).isNull();
    }

    /**
     * Verifies {@code list} with no matching products returns an empty last page without the second query.
     */
    @Test
    void listOfNothingSkipsTheSecondQuery() {
        stubIdPage(List.of());

        CursorPage<StoredProduct> page = productServiceImpl.list(query(CursorPageRequest.first()));

        assertThat(page.items()).isEmpty();
        assertThat(page.nextCursor()).isNull();
        verify(productRepo, never()).findWithUnits(anyList());
    }

    /**
     * Verifies {@code update} without a cost saves the normalized details, flushes, records no price change, and
     * returns the product naming the user.
     */
    @Test
    void updateSavesTheDetails() {
        stubProduct();
        ProductDetails details = new ProductDetails(NEW_SKU, NEW_NAME, null, SPACED_BARCODE, VatClass.ZERO_RATED,
                REORDER_POINT);

        StoredProduct saved = productServiceImpl.update(edit(VERSION, details, null));

        verify(productRepo).flush();
        verifyNoInteractions(categoryRepo, productPriceChangeRepo);
        assertThat(saved.sku()).isEqualTo(NEW_SKU);
        assertThat(saved.name()).isEqualTo(NEW_NAME);
        assertThat(saved.barcode()).isEqualTo(BARCODE);
        assertThat(saved.vatClass()).isEqualTo(VatClass.ZERO_RATED);
        assertThat(saved.updatedBy()).isEqualTo(USER_ID);
        assertThat(saved.avgCost()).isEqualTo(BigDecimal.valueOf(COST_PRICE).setScale(COST_SCALE));
    }

    /**
     * Verifies {@code update} with the cost the product already has records no price change.
     */
    @Test
    void updateWithTheSameCostRecordsNothing() {
        stubProduct();

        productServiceImpl.update(edit(VERSION, productDetails(), COST_PRICE));

        verifyNoInteractions(productPriceChangeRepo);
    }

    /**
     * Verifies {@code update} with a new cost stores it and records the old and new cost, with no unit, by the user
     * at the change time.
     */
    @Test
    void updateRecordsACostChange() {
        stubProduct();

        StoredProduct saved = productServiceImpl.update(edit(VERSION, productDetails(), NEW_COST_PRICE));

        ArgumentCaptor<ProductPriceChange> recorded = ArgumentCaptor.forClass(ProductPriceChange.class);
        verify(productPriceChangeRepo).save(recorded.capture());
        ProductPriceChange change = recorded.getValue();
        BigDecimal newCost = BigDecimal.valueOf(NEW_COST_PRICE).setScale(COST_SCALE);
        assertThat(saved.avgCost()).isEqualTo(newCost);
        assertThat(change.getProductId()).isEqualTo(PRODUCT_ID);
        assertThat(change.getUnitId()).isNull();
        assertThat(change.getOldPrice()).isEqualTo(BigDecimal.valueOf(COST_PRICE).setScale(COST_SCALE));
        assertThat(change.getNewPrice()).isEqualTo(newCost);
        assertThat(change.getCreatedBy()).isEqualTo(USER_ID);
        assertThat(change.getCreatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies {@code update} into another category checks it is active and stores it.
     */
    @Test
    void updateIntoAnotherCategoryChecksIt() {
        stubProduct(CATEGORY_ID);
        when(categoryRepo.existsActive(OTHER_CATEGORY_ID)).thenReturn(true);

        StoredProduct saved = productServiceImpl.update(edit(VERSION, inCategory(OTHER_CATEGORY_ID), null));

        assertThat(saved.categoryId()).isEqualTo(OTHER_CATEGORY_ID);
    }

    /**
     * Verifies {@code update} keeping the product's category, or taking it out of one, checks no category.
     */
    @Test
    void updateKeepingOrClearingTheCategoryChecksNone() {
        stubProduct(CATEGORY_ID);

        productServiceImpl.update(edit(VERSION, inCategory(CATEGORY_ID), null));
        StoredProduct cleared = productServiceImpl.update(edit(VERSION, productDetails(), null));

        verifyNoInteractions(categoryRepo);
        assertThat(cleared.categoryId()).isNull();
    }

    /**
     * Verifies {@code update} into an inactive category is {@code VALIDATION_FAILED} and flushes nothing.
     */
    @Test
    void updateIntoAnInactiveCategoryIsRefused() {
        stubProduct();

        Throwable thrown = catchThrowable(() -> productServiceImpl.update(edit(VERSION, inCategory(CATEGORY_ID),
                null)));

        assertFailure(thrown, CommonErrorCode.VALIDATION_FAILED, String.format(DETAIL_CATEGORY_NOT_ACTIVE,
                CATEGORY_ID));
        verify(productRepo, never()).flush();
    }

    /**
     * Verifies {@code update} of a product missing from the business is {@code NOT_FOUND}.
     */
    @Test
    void updateOfMissingProductIsNotFound() {
        when(productRepo.findWithUnitsById(PRODUCT_ID)).thenReturn(Optional.empty());

        Throwable thrown = catchThrowable(() -> productServiceImpl.update(edit(VERSION, productDetails(), null)));

        assertFailure(thrown, CommonErrorCode.NOT_FOUND, String.format(DETAIL_PRODUCT_NOT_FOUND, PRODUCT_ID));
    }

    /**
     * Verifies {@code update} at a version other than the stored one is {@code CONFLICT} and flushes nothing.
     */
    @Test
    void updateAtStaleVersionConflicts() {
        stubProduct();

        Throwable thrown = catchThrowable(() -> productServiceImpl.update(edit(STALE_VERSION, productDetails(),
                null)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_PRODUCT_CHANGED, PRODUCT_ID,
                STALE_VERSION));
        verify(productRepo, never()).flush();
    }

    /**
     * Verifies {@code update} turns a clash on the SKU index at flush into {@code CONFLICT} naming the new SKU.
     */
    @Test
    void updateRefusesATakenSku() {
        stubProduct();
        doThrow(violation(UX_PRODUCT_BUSINESS_SKU)).when(productRepo).flush();
        ProductDetails details = new ProductDetails(NEW_SKU, PRODUCT_NAME, null, null, VatClass.STANDARD,
                REORDER_POINT);

        Throwable thrown = catchThrowable(() -> productServiceImpl.update(edit(VERSION, details, null)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_SKU_TAKEN, NEW_SKU));
    }

    /**
     * Verifies {@code update} turns a concurrent change caught on flush into {@code CONFLICT}, keeping the cause.
     */
    @Test
    void updateLosingARaceConflicts() {
        stubProduct();
        OptimisticLockingFailureException race = new OptimisticLockingFailureException(PRODUCT_NAME);
        doThrow(race).when(productRepo).flush();

        Throwable thrown = catchThrowable(() -> productServiceImpl.update(edit(VERSION, productDetails(), null)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_PRODUCT_CHANGED, PRODUCT_ID, VERSION));
        assertThat(thrown).hasCause(race);
    }

    /**
     * Verifies {@code changeStatus} deactivates the product, flushes, and returns it naming the user.
     */
    @Test
    void changeStatusDeactivates() {
        stubProduct();

        StoredProduct saved = productServiceImpl.changeStatus(statusChange(false));

        verify(productRepo).flush();
        assertThat(saved.active()).isFalse();
        assertThat(saved.updatedBy()).isEqualTo(USER_ID);
    }

    /**
     * Verifies {@code changeStatus} to the state the product is already in returns it unchanged without a flush.
     */
    @Test
    void changeStatusToTheSameStateIsANoOp() {
        Product product = stubProduct();

        StoredProduct saved = productServiceImpl.changeStatus(statusChange(true));

        verify(productRepo, never()).flush();
        assertThat(saved).isEqualTo(StoredProduct.from(product));
        assertThat(saved.updatedBy()).isNull();
    }

    /**
     * Verifies {@code changeStatus} turns a concurrent change caught on flush into {@code CONFLICT}, keeping the
     * cause.
     */
    @Test
    void changeStatusLosingARaceConflicts() {
        stubProduct();
        OptimisticLockingFailureException race = new OptimisticLockingFailureException(PRODUCT_NAME);
        doThrow(race).when(productRepo).flush();

        Throwable thrown = catchThrowable(() -> productServiceImpl.changeStatus(statusChange(false)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_PRODUCT_CHANGED, PRODUCT_ID, VERSION));
        assertThat(thrown).hasCause(race);
    }

    /**
     * Captures the product {@code create} saved and flushed.
     *
     * @return the product
     */
    private Product savedProduct() {
        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(productRepo).saveAndFlush(saved.capture());
        return saved.getValue();
    }

    /**
     * Stubs {@code findBy} to run the service's query function on a fluent query that returns views of {@code ids}.
     *
     * @param ids the IDs the page query finds, in order
     * @return the fluent query, to verify how it was built
     */
    @SuppressWarnings("unchecked")
    private SpecificationFluentQuery<Object> stubIdPage(List<UUID> ids) {
        SpecificationFluentQuery<Object> fluentQuery = mock(SpecificationFluentQuery.class, RETURNS_SELF);
        List<ProductIdView> views = ids.stream().map(id -> (ProductIdView) () -> id).toList();
        when(fluentQuery.all()).thenReturn((List<Object>) (List<?>) views);
        when(productRepo.findBy(ArgumentMatchers.<Specification<Product>>any(), any())).thenAnswer(invocation ->
                invocation.<Function<SpecificationFluentQuery<Object>, ?>>getArgument(1).apply(fluentQuery));
        return fluentQuery;
    }

    /**
     * Stubs {@code findWithUnitsById} of {@code PRODUCT_ID} with an active product in no category.
     *
     * @return the stubbed product
     */
    private Product stubProduct() {
        return stubProduct(null);
    }

    /**
     * Stubs {@code findWithUnitsById} of {@code PRODUCT_ID} with an active product in {@code categoryId}, costing
     * {@code COST_PRICE}, with its base and pack units.
     *
     * @param categoryId the product's category, or {@code null} for none
     * @return the stubbed product
     */
    private Product stubProduct(@Nullable UUID categoryId) {
        Product product = new Product(PRODUCT_ID, NOW, Ids.newId(), BUSINESS_ID, DEFAULT_CURRENCY,
                inCategory(categoryId), COST_PRICE);
        product.addUnit(Ids.newId(), baseUnit());
        product.addUnit(Ids.newId(), packUnit());
        when(productRepo.findWithUnitsById(PRODUCT_ID)).thenReturn(Optional.of(product));
        return product;
    }

    /**
     * Builds a product with ID {@code id} and its base unit.
     *
     * @param id the product's ID
     * @return the product
     */
    private static Product product(UUID id) {
        Product product = new Product(id, NOW, USER_ID, BUSINESS_ID, DEFAULT_CURRENCY, productDetails(), COST_PRICE);
        product.addUnit(Ids.newId(), new NewUnit(BASE_UNIT_NAME, BASE_UNIT_QTY, BASE_SELL_PRICE));
        return product;
    }

    /**
     * Builds {@code productDetails()} in {@code categoryId}.
     *
     * @param categoryId the category, or {@code null} for none
     * @return the details
     */
    private static ProductDetails inCategory(@Nullable UUID categoryId) {
        return new ProductDetails(SKU, PRODUCT_NAME, categoryId, BARCODE, VatClass.STANDARD, REORDER_POINT);
    }

    /**
     * Builds a new product of {@code BUSINESS_ID} by {@code USER_ID} with the fixture base unit.
     *
     * @param details   the details
     * @param costPrice the cost, or {@code null} for none
     * @param packUnits the pack units
     * @return the new product
     */
    private static NewProduct newProduct(ProductDetails details, @Nullable Long costPrice, List<NewUnit> packUnits) {
        return new NewProduct(BUSINESS_ID, USER_ID, details, costPrice, baseUnit(), packUnits);
    }

    /**
     * Builds an edit of {@code PRODUCT_ID} by {@code USER_ID}.
     *
     * @param version   the version the caller read
     * @param details   the new details
     * @param costPrice the new cost, or {@code null} to keep it
     * @return the edit
     */
    private static ProductEdit edit(long version, ProductDetails details, @Nullable Long costPrice) {
        return new ProductEdit(PRODUCT_ID, version, USER_ID, details, costPrice);
    }

    /**
     * Builds a status change of {@code PRODUCT_ID} at {@code VERSION} to {@code active}.
     *
     * @param active the state asked for
     * @return the change
     */
    private static ProductStatusChange statusChange(boolean active) {
        return new ProductStatusChange(PRODUCT_ID, VERSION, USER_ID, active);
    }

    /**
     * Builds an unfiltered list query for {@code pageRequest}.
     *
     * @param pageRequest the page
     * @return the query
     */
    private static ProductListQuery query(CursorPageRequest pageRequest) {
        return new ProductListQuery(null, null, null, null, pageRequest);
    }

    /**
     * Builds the violation Spring reports when MySQL names {@code constraint} in a duplicate-key error, wrapping the
     * {@code SQLException} directly as it does on the real stack.
     *
     * @param constraint the constraint's name
     * @return the violation
     */
    private static DataIntegrityViolationException violation(String constraint) {
        String message = String.format(MYSQL_DUPLICATE_KEY, SKU, constraint);
        return new DataIntegrityViolationException(message,
                new SQLIntegrityConstraintViolationException(message, SQL_STATE_CONSTRAINT, MYSQL_DUPLICATE_KEY_CODE));
    }

    /**
     * Asserts {@code thrown} is a {@code CrateoException} with {@code errorCode} and {@code detail}.
     *
     * @param thrown    what the call threw
     * @param errorCode the expected error code
     * @param detail    the expected message
     */
    private static void assertFailure(Throwable thrown, CommonErrorCode errorCode, String detail) {
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(errorCode);
    }

    /**
     * Verifies {@code find} summarises each product the repo returns, with its units, and makes one repo call.
     */
    @Test
    void findSummarisesProductsWithTheirUnits() {
        Product product = InventoryTestFixtures.product(Ids.newId());
        ProductsQuery query = new ProductsQuery(Ids.newId(), java.util.Set.of(product.getId()));
        when(productRepo.findWithUnits(query.productIds())).thenReturn(List.of(product));

        FindProductsResult result = productServiceImpl.find(query);

        assertThat(result.products()).singleElement().satisfies(summary -> {
            assertThat(summary.productId()).isEqualTo(product.getId());
            assertThat(summary.sku()).isEqualTo(product.getSku());
            assertThat(summary.name()).isEqualTo(product.getName());
            assertThat(summary.vatClass()).isEqualTo(product.getVatClass());
            assertThat(summary.active()).isTrue();
            assertThat(summary.units()).hasSize(2);
        });
    }
}
