package com.crateo.inventory.core.repo;

import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.StockTestFixtures.UNIT_COST;
import static com.crateo.inventory.core.TransferTestFixtures.NOTE;
import static com.crateo.inventory.core.TransferTestFixtures.SENT_BASE;
import static com.crateo.inventory.core.TransferTestFixtures.SENT_PACKS;
import static com.crateo.inventory.core.TransferTestFixtures.newLine;
import static com.crateo.inventory.core.TransferTestFixtures.transfer;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIGHEST_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.LOWEST_ID;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.inventory.core.entity.StockTransfer;
import com.crateo.inventory.core.enums.TransferStatus;
import com.crateo.inventory.core.model.transfer.NewTransferLine;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;

/**
 * Runs {@code StockTransferRepo} against the real inventory schema: the round trip of a transfer and its lines, the
 * lookup for a location and a tenant, the receipt's update, the one line per product, and {@code findPage}. Starting
 * the database also validates the {@code StockTransfer} and {@code StockTransferLine} mappings against changeSets
 * {@code inventory-011} and {@code inventory-012}.
 */
@Tag(INTEGRATION)
class StockTransferRepoIntegrationTest {

    private static final int PAGE_SIZE = 10;
    private static final int SMALL_PAGE_SIZE = 1;
    private static final long ARRIVED_BASE = SENT_BASE - 1;
    private static final String UX_STOCK_TRANSFER_LINE_PRODUCT = "ux_stock_transfer_line_product";

    private final ModuleDatabase moduleDatabase = InventoryDatabase.get();
    private final StockTransferRepo stockTransferRepo = moduleDatabase.repository(StockTransferRepo.class);

    private final UUID businessId = Ids.newId();
    private final UUID otherBusinessId = Ids.newId();
    private UUID fromId;
    private UUID toId;
    private UUID otherLocationId;
    private UUID productId;

    /**
     * Empties the inventory tables and saves three locations and a product for the business, so each test starts from
     * a known state.
     */
    @BeforeEach
    void prepareRows() {
        moduleDatabase.deleteAll();
        fromId = StockRows.saveLocation(moduleDatabase, businessId);
        toId = StockRows.saveLocation(moduleDatabase, businessId);
        otherLocationId = StockRows.saveLocation(moduleDatabase, businessId);
        productId = StockRows.saveProduct(moduleDatabase, businessId);
    }

    /**
     * Verifies a transfer reads back with every column and its line intact, the cost keeping its four decimals, and
     * nothing received yet.
     */
    @Test
    void saveRoundTrips() {
        StockTransfer saved = save(transfer(businessId, fromId, toId, newLine(productId)));

        StockTransfer found = find(saved.getId(), toId).orElseThrow();

        assertThat(found.getFromLocationId()).isEqualTo(fromId);
        assertThat(found.getToLocationId()).isEqualTo(toId);
        assertThat(found.getStatus()).isEqualTo(TransferStatus.SENT);
        assertThat(found.getNote()).isEqualTo(NOTE);
        assertThat(found.getSentBy()).isEqualTo(saved.getSentBy());
        assertThat(found.getSentAt()).isEqualTo(NOW);
        assertThat(found.getReceivedBy()).isNull();
        assertThat(found.getReceivedAt()).isNull();
        assertThat(found.getVersion()).isZero();
        assertThat(found.getLines()).singleElement().satisfies(line -> {
            assertThat(line.getProductId()).isEqualTo(productId);
            assertThat(line.getEnteredQty()).isEqualTo(SENT_PACKS);
            assertThat(line.getQtyBaseSent()).isEqualTo(SENT_BASE);
            assertThat(line.getQtyBaseReceived()).isNull();
            assertThat(line.getUnitCost()).isEqualByComparingTo(UNIT_COST);
        });
    }

    /**
     * Verifies {@code findWithLinesAt} finds a transfer for its source and its destination, and for no other
     * location.
     */
    @Test
    void findsATransferForItsTwoLocationsOnly() {
        StockTransfer saved = save(transfer(businessId, fromId, toId, newLine(productId)));

        assertThat(find(saved.getId(), fromId)).isPresent();
        assertThat(find(saved.getId(), toId)).isPresent();
        assertThat(find(saved.getId(), otherLocationId)).isEmpty();
    }

    /**
     * Verifies a tenant scope sees only its own business's transfers.
     */
    @Test
    void tenantScopeSeesOnlyItsBusiness() {
        UUID otherFrom = StockRows.saveLocation(moduleDatabase, otherBusinessId);
        UUID otherTo = StockRows.saveLocation(moduleDatabase, otherBusinessId);
        UUID otherProduct = StockRows.saveProduct(moduleDatabase, otherBusinessId);
        StockTransfer own = save(transfer(businessId, fromId, toId, newLine(productId)));
        StockTransfer foreign = moduleDatabase.inTransaction(TenantId.of(otherBusinessId),
                () -> stockTransferRepo.saveAndFlush(transfer(otherBusinessId, otherFrom, otherTo,
                        newLine(otherProduct))));

        List<StockTransfer> all = moduleDatabase.inTransaction(TenantId.of(businessId), stockTransferRepo::findAll);

        assertThat(all).extracting(StockTransfer::getId).containsExactly(own.getId());
        assertThat(find(foreign.getId(), otherFrom)).isEmpty();
    }

    /**
     * Verifies {@code findWithLinesForUpdate} loads the transfer with its lines inside a transaction.
     */
    @Test
    void locksATransferWithItsLines() {
        UUID otherProductId = StockRows.saveProduct(moduleDatabase, businessId);
        StockTransfer saved = save(transfer(businessId, fromId, toId, newLine(productId), newLine(otherProductId)));

        Optional<StockTransfer> locked = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockTransferRepo.findWithLinesForUpdate(saved.getId()));

        assertThat(locked).isPresent();
        assertThat(locked.get().getLines()).hasSize(2);
    }

    /**
     * Verifies marking a transfer received stores the status, who and when, what arrived of each line, and moves the
     * version on.
     */
    @Test
    void receiptIsStored() {
        StockTransfer saved = save(transfer(businessId, fromId, toId, newLine(productId)));
        UUID receiver = Ids.newId();

        moduleDatabase.inTransaction(TenantId.of(businessId), () -> {
            StockTransfer loaded = stockTransferRepo.findWithLinesForUpdate(saved.getId()).orElseThrow();
            loaded.markReceived(receiver, NOW.plusSeconds(60L), Map.of(productId, ARRIVED_BASE));
            return stockTransferRepo.saveAndFlush(loaded);
        });

        StockTransfer found = find(saved.getId(), toId).orElseThrow();
        assertThat(found.getStatus()).isEqualTo(TransferStatus.RECEIVED);
        assertThat(found.getReceivedBy()).isEqualTo(receiver);
        assertThat(found.getReceivedAt()).isEqualTo(NOW.plusSeconds(60L));
        assertThat(found.getVersion()).isEqualTo(1L);
        assertThat(found.getLines().getFirst().getQtyBaseReceived()).isEqualTo(ARRIVED_BASE);
        assertThat(found.getLines().getFirst().getQtyBaseLost()).isEqualTo(1L);
    }

    /**
     * Verifies a transfer cannot carry one product on two lines: the unique index refuses it.
     */
    @Test
    void aProductIsOnOneLineOnly() {
        NewTransferLine line = newLine(productId);
        StockTransfer duplicated = transfer(businessId, fromId, toId, line);
        duplicated.addLine(Ids.newId(), line);

        Throwable thrown = catchThrowable(() -> save(duplicated));

        assertThat(thrown).hasStackTraceContaining(UX_STOCK_TRANSFER_LINE_PRODUCT);
    }

    /**
     * Verifies {@code findPage} lists a location's transfers whichever end it is, in ID order either way, stops at
     * the limit, filters by status, and leaves out the transfers of other locations.
     */
    @Test
    void findPageFiltersAndSorts() {
        StockTransfer outgoing = save(transfer(businessId, toId, fromId, newLine(productId)));
        StockTransfer incoming = save(transfer(businessId, fromId, toId, newLine(productId)));
        StockTransfer received = save(transfer(businessId, fromId, toId, newLine(productId)));
        markReceived(received.getId());
        save(transfer(businessId, fromId, otherLocationId, newLine(productId)));

        assertThat(findPage(toId, null, SortDirection.ASC, PAGE_SIZE))
                .containsExactly(outgoing.getId(), incoming.getId(), received.getId());
        assertThat(findPage(toId, null, SortDirection.DESC, PAGE_SIZE))
                .containsExactly(received.getId(), incoming.getId(), outgoing.getId());
        assertThat(findPage(toId, null, SortDirection.ASC, SMALL_PAGE_SIZE)).containsExactly(outgoing.getId());
        assertThat(findPage(toId, TransferStatus.SENT, SortDirection.ASC, PAGE_SIZE))
                .containsExactly(outgoing.getId(), incoming.getId());
        assertThat(findPage(toId, TransferStatus.RECEIVED, SortDirection.ASC, PAGE_SIZE))
                .containsExactly(received.getId());
    }

    /**
     * Saves {@code transfer} in the business's tenant scope and flushes, so constraint failures surface here.
     *
     * @param transfer the transfer with its lines
     * @return the saved transfer
     */
    private StockTransfer save(StockTransfer transfer) {
        return moduleDatabase.inTransaction(TenantId.of(businessId), () -> stockTransferRepo.saveAndFlush(transfer));
    }

    /**
     * Reads transfer {@code transferId} with its lines for {@code locationId}.
     *
     * @param transferId the transfer
     * @param locationId the location asking
     * @return the transfer, if it is that location's
     */
    private Optional<StockTransfer> find(UUID transferId, UUID locationId) {
        return moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockTransferRepo.findWithLinesAt(transferId, locationId));
    }

    /**
     * Marks transfer {@code transferId} received in full.
     *
     * @param transferId the transfer
     */
    private void markReceived(UUID transferId) {
        moduleDatabase.inTransaction(TenantId.of(businessId), () -> {
            StockTransfer loaded = stockTransferRepo.findWithLinesForUpdate(transferId).orElseThrow();
            loaded.markReceived(Ids.newId(), NOW, Map.of());
            return stockTransferRepo.saveAndFlush(loaded);
        });
    }

    /**
     * Pages {@code locationId}'s transfers in {@code direction}.
     *
     * @param locationId the location
     * @param status     the only status to list, or {@code null} for all
     * @param direction  the sort direction
     * @param size       the most rows to return
     * @return the transfer IDs
     */
    private List<UUID> findPage(UUID locationId, TransferStatus status, SortDirection direction, int size) {
        CursorPageRequest pageRequest = new CursorPageRequest(null, size, direction);
        String statusName = Objects.isNull(status) ? null : status.name();
        return moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockTransferRepo.findPage(IdCursors.sort(pageRequest), Limit.of(size), LOWEST_ID, HIGHEST_ID,
                        locationId, statusName)).stream().map(StockTransfer::getId).toList();
    }
}
