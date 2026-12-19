package com.crateo.inventory.core.repo;

import static com.crateo.inventory.core.InventoryTestFixtures.BASE_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.BASE_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.CLOCK;
import static com.crateo.inventory.core.InventoryTestFixtures.COST_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_QTY;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.PRODUCT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.REORDER_POINT;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.baseUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.category;
import static com.crateo.inventory.core.InventoryTestFixtures.packUnit;
import static com.crateo.inventory.core.constant.product.ProductConstants.BASE_UNIT_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.COST_SCALE;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PACK_QTY_TAKEN;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PRODUCT_CHANGED;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_UNIT_NAME_TAKEN;
import static com.crateo.inventory.core.constant.product.ProductConstants.UX_PRODUCT_BUSINESS_BARCODE;
import static com.crateo.inventory.core.constant.product.ProductConstants.UX_PRODUCT_BUSINESS_SKU;
import static com.crateo.platform.contracts.money.MoneyConstants.DEFAULT_CURRENCY;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIGHEST_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.LOWEST_ID;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.tuple;

import com.crateo.inventory.core.component.ProductLoader;
import com.crateo.inventory.core.entity.Category;
import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.entity.ProductPriceChange;
import com.crateo.inventory.core.entity.ProductUnit;
import com.crateo.platform.contracts.tax.VatClass;
import com.crateo.inventory.core.model.product.NewPackUnit;
import com.crateo.inventory.core.model.product.NewUnit;
import com.crateo.inventory.core.model.product.ProductDetails;
import com.crateo.inventory.core.model.product.ProductEdit;
import com.crateo.inventory.core.model.product.ProductIdView;
import com.crateo.inventory.core.model.product.ProductListQuery;
import com.crateo.inventory.core.model.product.StoredProduct;
import com.crateo.inventory.core.model.product.StoredUnit;
import com.crateo.inventory.core.model.product.UnitEdit;
import com.crateo.inventory.core.model.product.UnitStatusChange;
import com.crateo.inventory.core.repo.specs.ProductSpecs;
import com.crateo.inventory.core.service.impl.product.ProductServiceImpl;
import com.crateo.inventory.core.service.impl.product.ProductUnitServiceImpl;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.persistence.ConstraintNames;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.IdRange;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.math.BigDecimal;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.apache.commons.lang3.Strings;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs {@code ProductRepo}, {@code ProductSpecs} and {@code ProductPriceChangeRepo} against the real inventory schema:
 * the round trip with units, tenant isolation, the unique SKU, barcode and unit indexes and the names MySQL reports
 * for them, the category foreign key, the filtered ID page, {@code ProductServiceImpl}'s list and cost change, and
 * {@code ProductUnitServiceImpl}'s unit changes with their version and price log, on real repositories. Starting the
 * database also validates the product mappings against changeSets {@code inventory-005} to {@code inventory-007}.
 */
@Tag(INTEGRATION)
class ProductRepoIntegrationTest {

    private static final String SKU_A = "COKE-35CL";
    private static final String SKU_A_OTHER_CASE = "coke-35cl";
    private static final String SKU_B = "FANTA-50CL";
    private static final String SKU_C = "SPRITE-50CL";
    private static final String BARCODE_A = "5449000000996";
    private static final String BARCODE_C = "5449000014535";
    private static final String PACK_NAME_OTHER_CASE = "CRATE";
    private static final String OTHER_PACK_NAME = "Pack";
    private static final long OTHER_PACK_QTY = 12L;
    private static final long NEW_COST_PRICE = 27_500L;
    private static final long NEW_SELL_PRICE = 720_000L;
    private static final long CHANGED_VERSION = 1L;
    private static final int PAGE_SIZE = 10;
    private static final int SMALL_PAGE_SIZE = 2;
    private static final int TWO_UNITS = 2;
    private static final long THREE_PRODUCTS = 3L;

    private final ModuleDatabase moduleDatabase = InventoryDatabase.get();
    private final ProductRepo productRepo = moduleDatabase.repository(ProductRepo.class);
    private final CategoryRepo categoryRepo = moduleDatabase.repository(CategoryRepo.class);
    private final ProductPriceChangeRepo productPriceChangeRepo =
            moduleDatabase.repository(ProductPriceChangeRepo.class);
    private final ProductLoader productLoader = new ProductLoader(productRepo);
    private final ProductServiceImpl productServiceImpl =
            new ProductServiceImpl(CLOCK, productRepo, categoryRepo, productPriceChangeRepo, productLoader);
    private final ProductUnitServiceImpl productUnitServiceImpl =
            new ProductUnitServiceImpl(CLOCK, productRepo, productPriceChangeRepo, productLoader);

    private final UUID businessId = Ids.newId();
    private final UUID otherBusinessId = Ids.newId();
    private final UUID createdBy = Ids.newId();
    private final UUID updatedBy = Ids.newId();

    /**
     * Empties the inventory tables, so each test starts from a known state.
     */
    @BeforeEach
    void emptyTables() {
        moduleDatabase.deleteAll();
    }

    /**
     * Verifies a product saved with its units in its business's scope reads back, units fetched with it, every
     * column intact and the cost at {@code COST_SCALE}.
     */
    @Test
    void saveWithUnitsRoundTrips() {
        UUID categoryId = saveCategory(businessId);
        UUID id = Ids.newId();
        save(businessId, product(id, businessId, details(SKU_A, categoryId, BARCODE_A), baseUnit(), packUnit()));

        Product found = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> productRepo.findWithUnitsById(id)).orElseThrow();

        assertThat(found.getBusinessId()).isEqualTo(businessId);
        assertThat(found.getSku()).isEqualTo(SKU_A);
        assertThat(found.getName()).isEqualTo(PRODUCT_NAME);
        assertThat(found.getCategoryId()).isEqualTo(categoryId);
        assertThat(found.getBarcode()).isEqualTo(BARCODE_A);
        assertThat(found.getVatClass()).isEqualTo(VatClass.STANDARD);
        assertThat(found.getReorderPoint()).isEqualTo(REORDER_POINT);
        assertThat(found.getCurrency()).isEqualTo(DEFAULT_CURRENCY.getCurrencyCode());
        assertThat(found.getAvgCost()).isEqualTo(BigDecimal.valueOf(COST_PRICE).setScale(COST_SCALE));
        assertThat(found.isActive()).isTrue();
        assertThat(found.getCreatedBy()).isEqualTo(createdBy);
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
        assertThat(found.getVersion()).isEqualTo(VERSION);
        assertThat(found.getUnits())
                .extracting(ProductUnit::getName, ProductUnit::getBaseQty, ProductUnit::getSellPrice,
                        ProductUnit::isActive)
                .containsExactlyInAnyOrder(
                        tuple(BASE_UNIT_NAME, BASE_UNIT_QTY, BASE_SELL_PRICE, true),
                        tuple(PACK_UNIT_NAME, PACK_QTY, PACK_SELL_PRICE, true));
    }

    /**
     * Verifies a tenant scope finds only its own business's products, alone or by a list of IDs.
     */
    @Test
    void tenantScopeSeesOnlyItsBusiness() {
        UUID id = Ids.newId();
        UUID otherId = Ids.newId();
        save(businessId, product(id, businessId, details(SKU_A, null, null), baseUnit()));
        save(otherBusinessId, product(otherId, otherBusinessId, details(SKU_A, null, null), baseUnit()));

        Optional<Product> other = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> productRepo.findWithUnitsById(otherId));
        List<Product> both = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> productRepo.findWithUnits(List.of(id, otherId)));

        assertThat(other).isEmpty();
        assertThat(both).extracting(Product::getId).containsExactly(id);
    }

    /**
     * Verifies {@code findWithUnits} returns each product once with its units already loaded, so they can be read
     * after the transaction.
     */
    @Test
    void findWithUnitsLoadsEachProductOnceWithItsUnits() {
        UUID first = Ids.newId();
        UUID second = Ids.newId();
        save(businessId, product(first, businessId, details(SKU_A, null, null), baseUnit(), packUnit()));
        save(businessId, product(second, businessId, details(SKU_B, null, null), baseUnit(), packUnit()));

        List<Product> found = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> productRepo.findWithUnits(List.of(first, second)));

        assertThat(found).extracting(Product::getId).containsExactlyInAnyOrder(first, second);
        assertThat(found).allSatisfy(product -> assertThat(product.getUnits()).hasSize(TWO_UNITS));
    }

    /**
     * Verifies {@code findWithUnitsForUpdate} returns each asked product of the business once, ordered by ID, with its
     * units loaded, and none of another business's.
     */
    @Test
    void findWithUnitsForUpdateLocksEachProductWithItsUnits() {
        UUID first = Ids.newId();
        UUID second = Ids.newId();
        UUID other = Ids.newId();
        save(businessId, product(first, businessId, details(SKU_A, null, null), baseUnit(), packUnit()));
        save(businessId, product(second, businessId, details(SKU_B, null, null), baseUnit(), packUnit()));
        save(otherBusinessId, product(other, otherBusinessId, details(SKU_A, null, null), baseUnit()));

        List<Product> found = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> productRepo.findWithUnitsForUpdate(List.of(second, first, other)));

        assertThat(found).extracting(Product::getId).containsExactlyElementsOf(List.of(first, second).stream()
                .sorted().toList());
        assertThat(found).allSatisfy(product -> assertThat(product.getUnits()).hasSize(TWO_UNITS));
    }

    /**
     * Verifies a business can't have two products whose SKUs differ only in case, MySQL naming
     * {@code UX_PRODUCT_BUSINESS_SKU} as the service expects, while another business may use the SKU.
     */
    @Test
    void skuIsUniquePerBusinessIgnoringCase() {
        save(businessId, product(Ids.newId(), businessId, details(SKU_A, null, null), baseUnit()));
        save(otherBusinessId, product(Ids.newId(), otherBusinessId, details(SKU_A, null, null), baseUnit()));

        Throwable thrown = catchThrowable(() -> save(businessId, product(Ids.newId(), businessId,
                details(SKU_A_OTHER_CASE, null, null), baseUnit())));

        assertThat(Strings.CI.endsWith(constraintName(thrown), UX_PRODUCT_BUSINESS_SKU)).isTrue();
    }

    /**
     * Verifies a business can't have two products with the same barcode, MySQL naming
     * {@code UX_PRODUCT_BUSINESS_BARCODE}, while any number of products may have none.
     */
    @Test
    void barcodeIsUniquePerBusinessWhenGiven() {
        save(businessId, product(Ids.newId(), businessId, details(SKU_A, null, BARCODE_A), baseUnit()));
        save(businessId, product(Ids.newId(), businessId, details(SKU_B, null, null), baseUnit()));
        save(businessId, product(Ids.newId(), businessId, details(SKU_C, null, null), baseUnit()));

        Throwable thrown = catchThrowable(() -> save(businessId, product(Ids.newId(), businessId,
                details(SKU_B + SKU_C, null, BARCODE_A), baseUnit())));

        assertThat(Strings.CI.endsWith(constraintName(thrown), UX_PRODUCT_BUSINESS_BARCODE)).isTrue();
        long products = moduleDatabase.inTransaction(productRepo::count);
        assertThat(products).isEqualTo(THREE_PRODUCTS);
    }

    /**
     * Verifies two units of one product may share neither a name, ignoring case, nor a quantity.
     */
    @Test
    void unitNameAndQuantityAreUniquePerProduct() {
        NewUnit sameName = new NewUnit(PACK_NAME_OTHER_CASE, OTHER_PACK_QTY, null);
        NewUnit sameQuantity = new NewUnit(OTHER_PACK_NAME, PACK_QTY, null);

        Throwable nameClash = catchThrowable(() -> save(businessId, product(Ids.newId(), businessId,
                details(SKU_A, null, null), baseUnit(), packUnit(), sameName)));
        Throwable quantityClash = catchThrowable(() -> save(businessId, product(Ids.newId(), businessId,
                details(SKU_B, null, null), baseUnit(), packUnit(), sameQuantity)));

        assertThat(nameClash).hasRootCauseInstanceOf(SQLIntegrityConstraintViolationException.class);
        assertThat(quantityClash).hasRootCauseInstanceOf(SQLIntegrityConstraintViolationException.class);
    }

    /**
     * Verifies a product can't name a category that doesn't exist.
     */
    @Test
    void unknownCategoryIsRefused() {
        Throwable thrown = catchThrowable(() -> save(businessId, product(Ids.newId(), businessId,
                details(SKU_A, Ids.newId(), null), baseUnit())));

        assertThat(thrown).hasRootCauseInstanceOf(SQLIntegrityConstraintViolationException.class);
    }

    /**
     * Verifies the {@code ProductSpecs} page, read through the ID projection, returns only this business's products
     * in ID order either way, keeps inside the bounds and limit, and applies each filter alone and together, the SKU
     * ignoring case.
     */
    @Test
    void specsPageFiltersSortsAndBounds() {
        UUID categoryId = saveCategory(businessId);
        List<UUID> ids = List.of(Ids.newId(), Ids.newId(), Ids.newId());
        save(businessId, product(ids.getFirst(), businessId, details(SKU_A, categoryId, BARCODE_A), baseUnit()));
        save(businessId, product(ids.get(1), businessId, details(SKU_B, null, null), baseUnit()));
        save(businessId, product(ids.getLast(), businessId, details(SKU_C, categoryId, BARCODE_C), baseUnit()));
        save(otherBusinessId, product(Ids.newId(), otherBusinessId, details(SKU_A, null, BARCODE_A), baseUnit()));
        deactivate(ids.get(1));
        IdRange all = new IdRange(LOWEST_ID, HIGHEST_ID);

        assertThat(page(all, SortDirection.ASC, PAGE_SIZE, filters(null, null, null, null)))
                .containsExactlyElementsOf(ids);
        assertThat(page(all, SortDirection.DESC, PAGE_SIZE, filters(null, null, null, null)))
                .containsExactlyElementsOf(ids.reversed());
        assertThat(page(new IdRange(ids.getFirst(), ids.getLast()), SortDirection.ASC, PAGE_SIZE,
                filters(null, null, null, null))).containsExactly(ids.get(1));
        assertThat(page(all, SortDirection.ASC, SMALL_PAGE_SIZE, filters(null, null, null, null)))
                .containsExactlyElementsOf(ids.subList(0, SMALL_PAGE_SIZE));
        assertThat(page(all, SortDirection.ASC, PAGE_SIZE, filters(false, null, null, null)))
                .containsExactly(ids.get(1));
        assertThat(page(all, SortDirection.ASC, PAGE_SIZE, filters(null, categoryId, null, null)))
                .containsExactly(ids.getFirst(), ids.getLast());
        assertThat(page(all, SortDirection.ASC, PAGE_SIZE, filters(null, null, SKU_A_OTHER_CASE, null)))
                .containsExactly(ids.getFirst());
        assertThat(page(all, SortDirection.ASC, PAGE_SIZE, filters(null, null, null, BARCODE_C)))
                .containsExactly(ids.getLast());
        assertThat(page(all, SortDirection.ASC, PAGE_SIZE, filters(true, categoryId, SKU_C, BARCODE_C)))
                .containsExactly(ids.getLast());
    }

    /**
     * Verifies {@code ProductServiceImpl.list} on the real repositories pages through this business's products with
     * their units, the cursor of the first page leading to the rest.
     */
    @Test
    void serviceListPagesThroughProductsWithUnits() {
        List<UUID> ids = List.of(Ids.newId(), Ids.newId(), Ids.newId());
        save(businessId, product(ids.getFirst(), businessId, details(SKU_A, null, null), baseUnit(), packUnit()));
        save(businessId, product(ids.get(1), businessId, details(SKU_B, null, null), baseUnit()));
        save(businessId, product(ids.getLast(), businessId, details(SKU_C, null, null), baseUnit()));
        save(otherBusinessId, product(Ids.newId(), otherBusinessId, details(SKU_A, null, null), baseUnit()));

        CursorPage<StoredProduct> first = list(new CursorPageRequest(null, SMALL_PAGE_SIZE, SortDirection.ASC));
        CursorPage<StoredProduct> rest = list(new CursorPageRequest(first.nextCursor(), SMALL_PAGE_SIZE,
                SortDirection.ASC));

        assertThat(first.items()).extracting(StoredProduct::id).containsExactlyElementsOf(ids.subList(0,
                SMALL_PAGE_SIZE));
        assertThat(first.items().getFirst().units()).extracting(StoredUnit::baseQty)
                .containsExactly(BASE_UNIT_QTY, PACK_QTY);
        assertThat(rest.items()).extracting(StoredProduct::id).containsExactly(ids.getLast());
        assertThat(rest.nextCursor()).isNull();
    }

    /**
     * Verifies {@code ProductServiceImpl.update} with a new cost, on the real repositories, stores it with a new
     * version and inserts one price change row naming the product, both costs and the user.
     */
    @Test
    void serviceUpdateRecordsTheCostChange() {
        UUID id = Ids.newId();
        save(businessId, product(id, businessId, details(SKU_A, null, null), baseUnit()));
        ProductEdit edit = new ProductEdit(id, VERSION, updatedBy, details(SKU_A, null, null), NEW_COST_PRICE);

        StoredProduct saved = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> productServiceImpl.update(edit));
        List<ProductPriceChange> changes = moduleDatabase.inTransaction(TenantId.of(businessId),
                productPriceChangeRepo::findAll);

        BigDecimal newCost = BigDecimal.valueOf(NEW_COST_PRICE).setScale(COST_SCALE);
        assertThat(saved.avgCost()).isEqualTo(newCost);
        assertThat(saved.version()).isEqualTo(CHANGED_VERSION);
        assertThat(changes).singleElement().satisfies(change -> {
            assertThat(change.getProductId()).isEqualTo(id);
            assertThat(change.getUnitId()).isNull();
            assertThat(change.getOldPrice()).isEqualTo(BigDecimal.valueOf(COST_PRICE).setScale(COST_SCALE));
            assertThat(change.getNewPrice()).isEqualTo(newCost);
            assertThat(change.getCreatedBy()).isEqualTo(updatedBy);
        });
    }

    /**
     * Verifies {@code ProductUnitServiceImpl.addUnit}, on the real repositories, inserts the pack unit and moves the
     * product's version on, so a later read sees both.
     */
    @Test
    void serviceAddUnitInsertsItAndMovesTheVersion() {
        UUID id = Ids.newId();
        save(businessId, product(id, businessId, details(SKU_A, null, null), baseUnit(), packUnit()));
        NewPackUnit newPackUnit = new NewPackUnit(id, VERSION, updatedBy,
                new NewUnit(OTHER_PACK_NAME, OTHER_PACK_QTY, null));

        StoredProduct saved = inScope(() -> productUnitServiceImpl.addUnit(newPackUnit));
        Product found = inScope(() -> productRepo.findWithUnitsById(id)).orElseThrow();

        assertThat(saved.version()).isEqualTo(CHANGED_VERSION);
        assertThat(found.getVersion()).isEqualTo(CHANGED_VERSION);
        assertThat(found.getUpdatedBy()).isEqualTo(updatedBy);
        assertThat(found.getUnits()).extracting(ProductUnit::getName)
                .containsExactlyInAnyOrder(BASE_UNIT_NAME, PACK_UNIT_NAME, OTHER_PACK_NAME);
    }

    /**
     * Verifies {@code addUnit} refuses a name another unit of the product has in another case with
     * {@code CONFLICT}, read from MySQL's own error, and leaves the product as it was.
     */
    @Test
    void serviceAddUnitRefusesANameInAnotherCase() {
        UUID id = Ids.newId();
        save(businessId, product(id, businessId, details(SKU_A, null, null), baseUnit(), packUnit()));
        NewPackUnit newPackUnit = new NewPackUnit(id, VERSION, updatedBy,
                new NewUnit(PACK_NAME_OTHER_CASE, OTHER_PACK_QTY, null));

        Throwable thrown = catchThrowable(() -> inScope(() -> productUnitServiceImpl.addUnit(newPackUnit)));
        Product found = inScope(() -> productRepo.findWithUnitsById(id)).orElseThrow();

        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(DETAIL_UNIT_NAME_TAKEN, id, PACK_NAME_OTHER_CASE));
        assertThat(found.getVersion()).isEqualTo(VERSION);
        assertThat(found.getUnits()).hasSize(TWO_UNITS);
    }

    /**
     * Verifies {@code addUnit} refuses the quantity of a deactivated unit with {@code CONFLICT}: inactive units keep
     * their quantity, so the user reactivates the old unit instead.
     */
    @Test
    void serviceAddUnitRefusesTheQuantityOfAnInactiveUnit() {
        UUID id = Ids.newId();
        Product product = product(id, businessId, details(SKU_A, null, null), baseUnit(), packUnit());
        save(businessId, product);
        UUID packUnitId = product.getUnits().getLast().getId();
        inScope(() -> productUnitServiceImpl.changeUnitStatus(new UnitStatusChange(id, packUnitId, VERSION,
                updatedBy, false)));
        NewPackUnit newPackUnit = new NewPackUnit(id, CHANGED_VERSION, createdBy,
                new NewUnit(OTHER_PACK_NAME, PACK_QTY, null));

        Throwable thrown = catchThrowable(() -> inScope(() -> productUnitServiceImpl.addUnit(newPackUnit)));

        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(DETAIL_PACK_QTY_TAKEN, id, PACK_QTY));
    }

    /**
     * Verifies {@code updateUnit}, on the real repositories, stores the new name and price, moves the product's
     * version on, and inserts one price change row naming the unit, both prices and the user.
     */
    @Test
    void serviceUpdateUnitRecordsThePriceChange() {
        UUID id = Ids.newId();
        Product product = product(id, businessId, details(SKU_A, null, null), baseUnit(), packUnit());
        save(businessId, product);
        UUID packUnitId = product.getUnits().getLast().getId();
        UnitEdit edit = new UnitEdit(id, packUnitId, VERSION, updatedBy, OTHER_PACK_NAME, NEW_SELL_PRICE);

        StoredProduct saved = inScope(() -> productUnitServiceImpl.updateUnit(edit));
        List<ProductPriceChange> changes = inScope(productPriceChangeRepo::findAll);

        assertThat(saved.version()).isEqualTo(CHANGED_VERSION);
        assertThat(saved.units()).extracting(StoredUnit::name, StoredUnit::sellPrice)
                .contains(tuple(OTHER_PACK_NAME, NEW_SELL_PRICE));
        assertThat(changes).singleElement().satisfies(change -> {
            assertThat(change.getProductId()).isEqualTo(id);
            assertThat(change.getUnitId()).isEqualTo(packUnitId);
            assertThat(change.getOldPrice()).isEqualByComparingTo(BigDecimal.valueOf(PACK_SELL_PRICE));
            assertThat(change.getNewPrice()).isEqualByComparingTo(BigDecimal.valueOf(NEW_SELL_PRICE));
            assertThat(change.getCreatedBy()).isEqualTo(updatedBy);
        });
    }

    /**
     * Verifies a unit change made on top of a version another change has already moved past is {@code CONFLICT}.
     */
    @Test
    void serviceUnitChangeOnAStaleVersionIsAConflict() {
        UUID id = Ids.newId();
        Product product = product(id, businessId, details(SKU_A, null, null), baseUnit(), packUnit());
        save(businessId, product);
        UUID packUnitId = product.getUnits().getLast().getId();
        inScope(() -> productUnitServiceImpl.updateUnit(new UnitEdit(id, packUnitId, VERSION, updatedBy,
                OTHER_PACK_NAME, null)));

        Throwable thrown = catchThrowable(() -> inScope(() -> productUnitServiceImpl.changeUnitStatus(
                new UnitStatusChange(id, packUnitId, VERSION, createdBy, false))));

        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(DETAIL_PRODUCT_CHANGED, id, VERSION));
    }

    /**
     * Runs {@code work} in a transaction in this business's tenant scope.
     *
     * @param work the work
     * @param <T>  the result type
     * @return its result
     */
    private <T> T inScope(Supplier<T> work) {
        return moduleDatabase.inTransaction(TenantId.of(businessId), work);
    }

    /**
     * Returns the constraint name {@code ConstraintNames} reads from {@code thrown}, as {@code ProductServiceImpl}
     * does.
     *
     * @param thrown what the save threw
     * @return the constraint's name
     */
    private static String constraintName(Throwable thrown) {
        return ConstraintNames.of(thrown).orElseThrow();
    }

    /**
     * Runs the {@code ProductSpecs} page in this business's scope through the ID projection.
     *
     * @param range     the exclusive ID bounds
     * @param direction the sort direction
     * @param size      the most rows to return
     * @param query     the filters
     * @return the IDs found, in order
     */
    private List<UUID> page(IdRange range, SortDirection direction, int size, ProductListQuery query) {
        CursorPageRequest pageRequest = new CursorPageRequest(null, size, direction);
        List<ProductIdView> found = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> productRepo.findBy(ProductSpecs.page(range, query), fluentQuery -> fluentQuery
                        .as(ProductIdView.class)
                        .sortBy(IdCursors.sort(pageRequest))
                        .limit(size)
                        .all()));
        return found.stream().map(ProductIdView::getId).toList();
    }

    /**
     * Runs {@code ProductServiceImpl.list} without filters in this business's scope.
     *
     * @param pageRequest the page
     * @return the page
     */
    private CursorPage<StoredProduct> list(CursorPageRequest pageRequest) {
        return moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> productServiceImpl.list(new ProductListQuery(null, null, null, null, pageRequest)));
    }

    /**
     * Builds list filters for the first page.
     *
     * @param active     the state, or {@code null}
     * @param categoryId the category, or {@code null}
     * @param sku        the SKU, or {@code null}
     * @param barcode    the barcode, or {@code null}
     * @return the filters
     */
    private static ProductListQuery filters(
            @Nullable Boolean active,
            @Nullable UUID categoryId,
            @Nullable String sku,
            @Nullable String barcode
    ) {
        return new ProductListQuery(active, categoryId, sku, barcode, CursorPageRequest.first());
    }

    /**
     * Builds standard-rated details named {@code PRODUCT_NAME} with {@code REORDER_POINT}.
     *
     * @param sku        the SKU
     * @param categoryId the category, or {@code null}
     * @param barcode    the barcode, or {@code null}
     * @return the details
     */
    private static ProductDetails details(String sku, @Nullable UUID categoryId, @Nullable String barcode) {
        return new ProductDetails(sku, PRODUCT_NAME, categoryId, barcode, VatClass.STANDARD, REORDER_POINT);
    }

    /**
     * Builds a product of {@code business} costing {@code COST_PRICE}, created by this test's user at {@code NOW},
     * with {@code units} in order.
     *
     * @param id       the product's ID
     * @param business the business it belongs to
     * @param details  the details
     * @param units    the units
     * @return the product
     */
    private Product product(UUID id, UUID business, ProductDetails details, NewUnit... units) {
        Product product = new Product(id, NOW, createdBy, business, DEFAULT_CURRENCY, details, COST_PRICE);
        for (NewUnit unit : units) {
            product.addUnit(Ids.newId(), unit);
        }
        return product;
    }

    /**
     * Saves {@code product} with its units in {@code scope}'s tenant scope and flushes, so constraint failures
     * surface here.
     *
     * @param scope   the business whose scope the save runs in
     * @param product the product
     */
    private void save(UUID scope, Product product) {
        moduleDatabase.inTransaction(TenantId.of(scope), () -> productRepo.saveAndFlush(product));
    }

    /**
     * Saves an active category for {@code business}.
     *
     * @param business the business
     * @return the category's ID
     */
    private UUID saveCategory(UUID business) {
        Category category = category(business);
        moduleDatabase.inTransaction(TenantId.of(business), () -> categoryRepo.saveAndFlush(category));
        return category.getId();
    }

    /**
     * Marks product {@code productId} of this business inactive, by this test's updater.
     *
     * @param productId the product
     */
    private void deactivate(UUID productId) {
        moduleDatabase.inTransaction(TenantId.of(businessId), () -> {
            Product product = productRepo.findById(productId).orElseThrow();
            product.changeActive(false, updatedBy, NOW);
            productRepo.flush();
            return product;
        });
    }
}
