package com.crateo.inventory.core.repo;

import static com.crateo.inventory.core.StockTestFixtures.ON_HAND;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.UX_STOCK_BALANCE_LOCATION_PRODUCT;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIGHEST_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.LOWEST_ID;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.inventory.core.entity.StockBalance;
import com.crateo.inventory.core.model.stock.ProductOnHandView;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.persistence.ConstraintNames;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.apache.commons.lang3.Strings;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;

/**
 * Runs {@code StockBalanceRepo} against the real inventory schema: the round trip, tenant isolation, the one balance
 * per product and location, the history lookup, the on-hand total across locations, the row lock and {@code findPage}.
 * Starting the database also validates the {@code StockBalance} mapping against changeSet {@code inventory-008}.
 */
@Tag(INTEGRATION)
class StockBalanceRepoIntegrationTest {

    private static final int PAGE_SIZE = 10;
    private static final int SMALL_PAGE_SIZE = 1;
    private static final long NEW_VERSION = 0L;

    private final ModuleDatabase moduleDatabase = InventoryDatabase.get();
    private final StockBalanceRepo stockBalanceRepo = moduleDatabase.repository(StockBalanceRepo.class);

    private final UUID businessId = Ids.newId();
    private final UUID otherBusinessId = Ids.newId();
    private UUID locationId;
    private UUID otherLocationId;
    private UUID productId;
    private UUID otherProductId;

    /**
     * Empties the inventory tables and saves two locations and two products for the business, so each test starts
     * from a known state.
     */
    @BeforeEach
    void prepareRows() {
        moduleDatabase.deleteAll();
        locationId = StockRows.saveLocation(moduleDatabase, businessId);
        otherLocationId = StockRows.saveLocation(moduleDatabase, businessId);
        productId = StockRows.saveProduct(moduleDatabase, businessId);
        otherProductId = StockRows.saveProduct(moduleDatabase, businessId);
    }

    /**
     * Verifies a balance reads back with every column intact, {@code reserved} defaulting to zero.
     */
    @Test
    void saveRoundTrips() {
        UUID id = StockRows.saveBalance(moduleDatabase, businessId, locationId, productId, ON_HAND);

        StockBalance found = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockBalanceRepo.findById(id)).orElseThrow();

        assertThat(found.getLocationId()).isEqualTo(locationId);
        assertThat(found.getProductId()).isEqualTo(productId);
        assertThat(found.getOnHand()).isEqualTo(ON_HAND);
        assertThat(found.getReserved()).isZero();
        assertThat(found.getVersion()).isEqualTo(NEW_VERSION);
    }

    /**
     * Verifies a tenant scope sees only its own business's balances.
     */
    @Test
    void tenantScopeSeesOnlyItsBusiness() {
        UUID id = StockRows.saveBalance(moduleDatabase, businessId, locationId, productId, ON_HAND);
        UUID otherLocation = StockRows.saveLocation(moduleDatabase, otherBusinessId);
        UUID otherProduct = StockRows.saveProduct(moduleDatabase, otherBusinessId);
        UUID otherId = StockRows.saveBalance(moduleDatabase, otherBusinessId, otherLocation, otherProduct, QTY);

        List<StockBalance> all = moduleDatabase.inTransaction(TenantId.of(businessId), stockBalanceRepo::findAll);
        Optional<StockBalance> other = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockBalanceRepo.findById(otherId));

        assertThat(all).extracting(StockBalance::getId).containsExactly(id);
        assertThat(other).isEmpty();
    }

    /**
     * Verifies a product has one balance per location: a second is refused by
     * {@code UX_STOCK_BALANCE_LOCATION_PRODUCT}, which the ledger relies on to detect two requests creating it.
     */
    @Test
    void oneBalancePerProductAndLocation() {
        StockRows.saveBalance(moduleDatabase, businessId, locationId, productId, ON_HAND);

        Throwable thrown = catchThrowable(
                () -> StockRows.saveBalance(moduleDatabase, businessId, locationId, productId, QTY));

        Optional<String> constraint = ConstraintNames.of(thrown);
        assertThat(constraint).isPresent();
        assertThat(Strings.CI.endsWith(constraint.get(), UX_STOCK_BALANCE_LOCATION_PRODUCT)).isTrue();
        assertThat(StockRows.saveBalance(moduleDatabase, businessId, otherLocationId, productId, QTY)).isNotNull();
    }

    /**
     * Verifies {@code lockAt} returns the balances held at the location for the asked products only, ordered by
     * product, and leaves out other locations, other products and other businesses.
     */
    @Test
    void lockAtReturnsTheLocationsBalancesByProduct() {
        StockRows.saveBalance(moduleDatabase, businessId, locationId, productId, ON_HAND);
        StockRows.saveBalance(moduleDatabase, businessId, locationId, otherProductId, QTY);
        StockRows.saveBalance(moduleDatabase, businessId, otherLocationId, productId, QTY);

        List<StockBalance> locked = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockBalanceRepo.lockAt(locationId, List.of(otherProductId, productId, Ids.newId())));

        assertThat(locked).extracting(StockBalance::getProductId)
                .containsExactlyElementsOf(Set.of(productId, otherProductId).stream().sorted().toList());
        assertThat(locked).extracting(StockBalance::getLocationId).containsOnly(locationId);
    }

    /**
     * Verifies {@code findProductIdsAt} names the asked products that have a balance at the location, however much
     * it holds, and none held elsewhere.
     */
    @Test
    void findProductIdsAtNamesProductsWithHistory() {
        StockRows.saveBalance(moduleDatabase, businessId, locationId, productId, 0L);
        StockRows.saveBalance(moduleDatabase, businessId, otherLocationId, otherProductId, QTY);

        Set<UUID> found = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockBalanceRepo.findProductIdsAt(locationId, List.of(productId, otherProductId)));

        assertThat(found).containsExactly(productId);
    }

    /**
     * Verifies {@code sumOnHand} totals each asked product's on-hand across the business's locations, and sees
     * nothing for a product with no balance.
     */
    @Test
    void sumOnHandTotalsAcrossLocations() {
        StockRows.saveBalance(moduleDatabase, businessId, locationId, productId, ON_HAND);
        StockRows.saveBalance(moduleDatabase, businessId, otherLocationId, productId, QTY);
        UUID unheld = StockRows.saveProduct(moduleDatabase, businessId);

        List<ProductOnHandView> totals = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockBalanceRepo.sumOnHand(List.of(productId, unheld)));

        assertThat(totals).hasSize(1);
        assertThat(totals.getFirst().getProductId()).isEqualTo(productId);
        assertThat(totals.getFirst().getOnHand()).isEqualTo(ON_HAND + QTY);
    }

    /**
     * Verifies {@code findPage} lists the location's balances in ID order either way, and with a product only that
     * product's.
     */
    @Test
    void findPageFiltersAndSorts() {
        UUID first = StockRows.saveBalance(moduleDatabase, businessId, locationId, productId, ON_HAND);
        UUID second = StockRows.saveBalance(moduleDatabase, businessId, locationId, otherProductId, QTY);
        StockRows.saveBalance(moduleDatabase, businessId, otherLocationId, productId, QTY);

        assertThat(findPage(SortDirection.ASC, PAGE_SIZE, null)).containsExactly(first, second);
        assertThat(findPage(SortDirection.DESC, PAGE_SIZE, null)).containsExactly(second, first);
        assertThat(findPage(SortDirection.ASC, PAGE_SIZE, otherProductId)).containsExactly(second);
        assertThat(findPage(SortDirection.ASC, SMALL_PAGE_SIZE, null)).containsExactly(first);
    }

    /**
     * Pages the location's balances in {@code direction}.
     *
     * @param direction the sort direction
     * @param size      the most rows to return
     * @param product   the only product to list, or {@code null}
     * @return the balance IDs
     */
    private List<UUID> findPage(SortDirection direction, int size, @Nullable UUID product) {
        CursorPageRequest pageRequest = new CursorPageRequest(null, size, direction);
        return moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockBalanceRepo.findPage(IdCursors.sort(pageRequest), Limit.of(size), LOWEST_ID, HIGHEST_ID,
                        locationId, product)).stream().map(StockBalance::getId).toList();
    }
}
