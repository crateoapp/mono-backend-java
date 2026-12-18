package com.crateo.inventory.core.repo;

import static com.crateo.inventory.core.InventoryTestFixtures.CLOCK;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.StockTestFixtures.draft;
import static com.crateo.inventory.core.StockTestFixtures.postingRequest;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.component.StockLedger;
import com.crateo.inventory.core.entity.StockBalance;
import com.crateo.inventory.core.entity.StockMovement;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.outbox.OutboxWriter;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * Runs {@code StockLedger} against the real inventory schema with a mocked outbox: movements and balances are saved
 * together, and two requests racing for the last units serialize on the balance row, so one succeeds and the other
 * is refused rather than taking stock below zero.
 */
@Tag(INTEGRATION)
class StockLedgerIntegrationTest {

    private static final int RACERS = 2;
    private static final long NOTHING = 0L;
    private static final long REMOVAL = -QTY;

    private final ModuleDatabase moduleDatabase = InventoryDatabase.get();
    private final StockBalanceRepo stockBalanceRepo = moduleDatabase.repository(StockBalanceRepo.class);
    private final StockMovementRepo stockMovementRepo = moduleDatabase.repository(StockMovementRepo.class);
    private final OutboxWriter outboxWriter = Mockito.mock(OutboxWriter.class);
    private final StockLedger stockLedger = new StockLedger(CLOCK, stockBalanceRepo, stockMovementRepo, outboxWriter);

    private final UUID businessId = Ids.newId();
    private UUID locationId;
    private UUID productId;

    /**
     * Empties the inventory tables and saves a location, a product and a balance holding {@code QTY} units, so each
     * test starts from a known state.
     */
    @BeforeEach
    void prepareRows() {
        moduleDatabase.deleteAll();
        locationId = StockRows.saveLocation(moduleDatabase, businessId);
        productId = StockRows.saveProduct(moduleDatabase, businessId);
        StockRows.saveBalance(moduleDatabase, businessId, locationId, productId, QTY);
    }

    /**
     * Verifies a first posting for a product with no balance creates it, saves the movement with the balance it left
     * and writes one event.
     */
    @Test
    void firstPostingCreatesTheBalance() {
        UUID newProduct = StockRows.saveProduct(moduleDatabase, businessId);

        moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockLedger.post(postingRequest(locationId, draft(newProduct, QTY))));

        List<StockBalance> balances = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockBalanceRepo.lockAt(locationId, List.of(newProduct)));
        assertThat(balances).singleElement().satisfies(balance -> assertThat(balance.getOnHand()).isEqualTo(QTY));
        assertThat(savedMovements()).hasSize(1);
        Mockito.verify(outboxWriter).writeAll(Mockito.anyList());
    }

    /**
     * Verifies two threads each removing all the stock held, at the same time: exactly one posts and the other gets
     * {@code CONFLICT}, the balance ends at zero, and one movement is saved.
     *
     * @throws InterruptedException when the test thread is interrupted
     */
    @Test
    void racingRemovalsOfTheLastUnitsAllowOnlyOne() throws InterruptedException {
        CountDownLatch ready = new CountDownLatch(RACERS);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(RACERS);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int racer = 0; racer < RACERS; racer++) {
            results.add(executor.submit(() -> removeAfter(ready, go)));
        }
        ready.await();
        go.countDown();
        executor.shutdown();

        long posted = results.stream().filter(StockLedgerIntegrationTest::succeeded).count();
        List<StockBalance> balances = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> stockBalanceRepo.lockAt(locationId, List.of(productId)));
        assertThat(posted).isEqualTo(1L);
        assertThat(balances).singleElement().satisfies(balance -> assertThat(balance.getOnHand()).isEqualTo(NOTHING));
        assertThat(savedMovements()).hasSize(1);
    }

    /**
     * Reads every movement saved for the business.
     *
     * @return the movements
     */
    private List<StockMovement> savedMovements() {
        return moduleDatabase.inTransaction(TenantId.of(businessId), stockMovementRepo::findAll);
    }

    /**
     * Waits for the starting signal, then removes {@code QTY} units in one transaction.
     *
     * @param ready counted down once this racer is set to go
     * @param go    released to start every racer together
     * @return {@code true} when the removal posted, {@code false} when it was refused with {@code CONFLICT}
     * @throws InterruptedException when interrupted while waiting
     */
    private Boolean removeAfter(CountDownLatch ready, CountDownLatch go) throws InterruptedException {
        ready.countDown();
        go.await();
        try {
            moduleDatabase.inTransaction(TenantId.of(businessId),
                    () -> stockLedger.post(postingRequest(locationId, draft(productId, REMOVAL))));
            return true;
        } catch (CrateoException e) {
            assertThat(e.errorCode()).isEqualTo(CommonErrorCode.CONFLICT);
            return false;
        }
    }

    /**
     * Reads a racer's outcome.
     *
     * @param future the racer
     * @return whether its removal posted
     */
    private static boolean succeeded(Future<Boolean> future) {
        try {
            return future.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (ExecutionException e) {
            throw new IllegalStateException(e.getCause());
        }
    }
}
