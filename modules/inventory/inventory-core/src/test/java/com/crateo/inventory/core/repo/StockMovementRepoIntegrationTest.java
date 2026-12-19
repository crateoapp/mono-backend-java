package com.crateo.inventory.core.repo;

import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.StockTestFixtures.ON_HAND;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.StockTestFixtures.REASON;
import static com.crateo.inventory.core.StockTestFixtures.UNIT_COST;
import static com.crateo.inventory.core.StockTestFixtures.draft;
import static com.crateo.inventory.core.StockTestFixtures.movement;
import static com.crateo.inventory.core.StockTestFixtures.postingRequest;
import static com.crateo.inventory.core.constant.stock.StockConstants.UX_STOCK_MOVEMENT_REVERSES;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIGHEST_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.LOWEST_ID;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.inventory.core.entity.StockMovement;
import com.crateo.inventory.core.enums.MovementType;
import com.crateo.inventory.core.enums.SourceType;
import com.crateo.inventory.core.model.stock.MovementDraft;
import com.crateo.inventory.core.model.stock.MovementSource;
import com.crateo.inventory.core.model.stock.PostingRequest;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.persistence.ConstraintNames;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.commons.lang3.Strings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;

/**
 * Runs {@code StockMovementRepo} against the real inventory schema: the round trip with every column, tenant
 * isolation, the one reversal per movement and {@code findPage}. Starting the database also validates the
 * {@code StockMovement} mapping against changeSet {@code inventory-009}.
 */
@Tag(INTEGRATION)
class StockMovementRepoIntegrationTest {

    private static final int PAGE_SIZE = 10;
    private static final int SMALL_PAGE_SIZE = 1;

    private final ModuleDatabase moduleDatabase = InventoryDatabase.get();
    private final StockMovementRepo stockMovementRepo = moduleDatabase.repository(StockMovementRepo.class);

    private final UUID businessId = Ids.newId();
    private final UUID otherBusinessId = Ids.newId();
    private UUID locationId;
    private UUID productId;

    /**
     * Empties the inventory tables and saves a location and a product for the business, so each test starts from a
     * known state.
     */
    @BeforeEach
    void prepareRows() {
        moduleDatabase.deleteAll();
        locationId = StockRows.saveLocation(moduleDatabase, businessId);
        productId = StockRows.saveProduct(moduleDatabase, businessId);
    }

    /**
     * Verifies a movement reads back with every column intact, the cost keeping its four decimals.
     */
    @Test
    void saveRoundTrips() {
        MovementDraft draft = draft(productId, QTY);
        PostingRequest request = postingRequest(locationId, draft);
        StockMovement saved = save(businessId, movement(businessId, request, draft, ON_HAND));

        StockMovement found = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockMovementRepo.findById(saved.getId())).orElseThrow();

        assertThat(found.getLocationId()).isEqualTo(locationId);
        assertThat(found.getProductId()).isEqualTo(productId);
        assertThat(found.getQtyBase()).isEqualTo(QTY);
        assertThat(found.getEnteredUnitId()).isEqualTo(draft.enteredUnitId());
        assertThat(found.getEnteredQty()).isEqualTo(QTY);
        assertThat(found.getUnitCost()).isEqualByComparingTo(UNIT_COST);
        assertThat(found.getType()).isEqualTo(MovementType.ADJUSTMENT);
        assertThat(found.getReason()).isEqualTo(REASON);
        assertThat(found.getReversesId()).isNull();
        assertThat(found.getBalanceAfter()).isEqualTo(ON_HAND);
        assertThat(found.getCreatedBy()).isEqualTo(request.userId());
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies a movement's source document reads back, and a movement without one reads back with none.
     */
    @Test
    void saveRoundTripsTheSourceDocument() {
        UUID transferId = Ids.newId();
        MovementDraft sourced = new MovementDraft(productId, MovementType.TRANSFER_OUT, -QTY, Ids.newId(), -QTY,
                UNIT_COST, null, null, new MovementSource(SourceType.TRANSFER, transferId));
        StockMovement with = save(businessId, movement(businessId, postingRequest(locationId, sourced), sourced,
                ON_HAND));
        StockMovement without = saveAdjustment(QTY);

        StockMovement foundWith = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockMovementRepo.findById(with.getId())).orElseThrow();
        StockMovement foundWithout = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockMovementRepo.findById(without.getId())).orElseThrow();

        assertThat(foundWith.getType()).isEqualTo(MovementType.TRANSFER_OUT);
        assertThat(foundWith.getSourceType()).isEqualTo(SourceType.TRANSFER);
        assertThat(foundWith.getSourceId()).isEqualTo(transferId);
        assertThat(foundWithout.getSourceType()).isNull();
        assertThat(foundWithout.getSourceId()).isNull();
    }

    /**
     * Verifies a tenant scope sees only its own business's movements.
     */
    @Test
    void tenantScopeSeesOnlyItsBusiness() {
        StockMovement own = saveAdjustment(QTY);
        UUID otherLocation = StockRows.saveLocation(moduleDatabase, otherBusinessId);
        UUID otherProduct = StockRows.saveProduct(moduleDatabase, otherBusinessId);
        MovementDraft otherDraft = draft(otherProduct, QTY);
        StockMovement other = save(otherBusinessId,
                movement(otherBusinessId, postingRequest(otherLocation, otherDraft), otherDraft, QTY));

        List<StockMovement> all = moduleDatabase.inTransaction(TenantId.of(businessId), stockMovementRepo::findAll);
        Optional<StockMovement> hidden = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockMovementRepo.findById(other.getId()));

        assertThat(all).extracting(StockMovement::getId).containsExactly(own.getId());
        assertThat(hidden).isEmpty();
    }

    /**
     * Verifies a movement can be reversed once: a second reversal of it is refused by
     * {@code UX_STOCK_MOVEMENT_REVERSES}, which the ledger turns into {@code CONFLICT}.
     */
    @Test
    void aMovementIsReversedOnce() {
        StockMovement original = saveAdjustment(QTY);
        save(businessId, reversal(original.getId()));

        Throwable thrown = catchThrowable(() -> save(businessId, reversal(original.getId())));

        Optional<String> constraint = ConstraintNames.of(thrown);
        assertThat(constraint).isPresent();
        assertThat(Strings.CI.endsWith(constraint.get(), UX_STOCK_MOVEMENT_REVERSES)).isTrue();
    }

    /**
     * Verifies {@code findPage} lists the product's movements at the location in ID order either way, stops at the
     * limit, and leaves out other products and locations.
     */
    @Test
    void findPageFiltersAndSorts() {
        StockMovement first = saveAdjustment(QTY);
        StockMovement second = saveAdjustment(ON_HAND);
        UUID otherProduct = StockRows.saveProduct(moduleDatabase, businessId);
        MovementDraft otherDraft = draft(otherProduct, QTY);
        save(businessId, movement(businessId, postingRequest(locationId, otherDraft), otherDraft, QTY));

        assertThat(findPage(SortDirection.ASC, PAGE_SIZE)).containsExactly(first.getId(), second.getId());
        assertThat(findPage(SortDirection.DESC, PAGE_SIZE)).containsExactly(second.getId(), first.getId());
        assertThat(findPage(SortDirection.ASC, SMALL_PAGE_SIZE)).containsExactly(first.getId());
    }

    /**
     * Saves an adjustment of {@code qty} units of the product at the location.
     *
     * @param qty the signed quantity
     * @return the saved movement
     */
    private StockMovement saveAdjustment(long qty) {
        MovementDraft draft = draft(productId, qty);
        return save(businessId, movement(businessId, postingRequest(locationId, draft), draft, ON_HAND));
    }

    /**
     * Builds a reversal of {@code reversedId} at the location.
     *
     * @param reversedId the movement reversed
     * @return the reversal
     */
    private StockMovement reversal(UUID reversedId) {
        MovementDraft draft = draft(productId, reversedId);
        return movement(businessId, postingRequest(locationId, draft), draft, ON_HAND);
    }

    /**
     * Saves {@code movement} in {@code scope}'s tenant scope and flushes, so constraint failures surface here.
     *
     * @param scope    the business whose scope the save runs in
     * @param movement the movement
     * @return the saved movement
     */
    private StockMovement save(UUID scope, StockMovement movement) {
        return moduleDatabase.inTransaction(TenantId.of(scope), () -> stockMovementRepo.saveAndFlush(movement));
    }

    /**
     * Pages the product's movements at the location in {@code direction}.
     *
     * @param direction the sort direction
     * @param size      the most rows to return
     * @return the movement IDs
     */
    private List<UUID> findPage(SortDirection direction, int size) {
        CursorPageRequest pageRequest = new CursorPageRequest(null, size, direction);
        return moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockMovementRepo.findPage(IdCursors.sort(pageRequest), Limit.of(size), LOWEST_ID, HIGHEST_ID,
                        locationId, productId)).stream().map(StockMovement::getId).toList();
    }
}
