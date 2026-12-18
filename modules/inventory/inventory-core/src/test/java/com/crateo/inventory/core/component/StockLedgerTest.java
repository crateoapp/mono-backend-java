package com.crateo.inventory.core.component;

import static com.crateo.inventory.core.InventoryTestFixtures.CLOCK;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.StockTestFixtures.ON_HAND;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.StockTestFixtures.draft;
import static com.crateo.inventory.core.StockTestFixtures.postingRequest;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_ALREADY_REVERSED;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_BALANCE_BUSY;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_INSUFFICIENT_STOCK;
import static com.crateo.inventory.core.constant.stock.StockConstants.NO_STOCK;
import static com.crateo.inventory.core.constant.stock.StockConstants.UX_STOCK_BALANCE_LOCATION_PRODUCT;
import static com.crateo.inventory.core.constant.stock.StockConstants.UX_STOCK_MOVEMENT_REVERSES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.inventory.api.event.StockMovementPosted;
import com.crateo.inventory.core.entity.StockBalance;
import com.crateo.inventory.core.entity.StockMovement;
import com.crateo.inventory.core.enums.MovementType;
import com.crateo.inventory.core.model.stock.MovementDraft;
import com.crateo.inventory.core.model.stock.PostingRequest;
import com.crateo.inventory.core.model.stock.StoredMovement;
import com.crateo.inventory.core.repo.StockBalanceRepo;
import com.crateo.inventory.core.repo.StockMovementRepo;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.outbox.OutboxWriter;
import com.crateo.platform.core.outbox.VersionedEvent;
import com.crateo.platform.core.tenant.TenantContext;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Unit tests for {@code StockLedger} with mocked repositories and outbox: movements and balances move together, stock
 * never goes below zero, new balances are created, events go out in one batch, and index clashes become
 * {@code CONFLICT}.
 */
class StockLedgerTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID PRODUCT_ID = Ids.newId();
    private static final UUID OTHER_PRODUCT_ID = Ids.newId();
    private static final String MYSQL_DUPLICATE_KEY = "Duplicate entry 'x' for key 'stock_movement.%s'";
    private static final String SQL_STATE_CONSTRAINT = "23000";
    private static final int MYSQL_DUPLICATE_KEY_CODE = 1062;
    private static final String OTHER_CONSTRAINT = "ck_stock_balance_on_hand";
    private static final long REMOVED = 4L;

    private final StockBalanceRepo stockBalanceRepo = mock(StockBalanceRepo.class);
    private final StockMovementRepo stockMovementRepo = mock(StockMovementRepo.class);
    private final OutboxWriter outboxWriter = mock(OutboxWriter.class);
    private final StockLedger stockLedger = new StockLedger(CLOCK, stockBalanceRepo, stockMovementRepo, outboxWriter);

    /**
     * Verifies a removal updates the locked balance, saves one movement with the on-hand it left, flushes, and writes
     * one {@code StockMovementPosted} event at the balance's version.
     */
    @Test
    void removalUpdatesTheBalanceAndWritesTheMovementAndEvent() {
        PostingRequest request = postingRequest(draft(PRODUCT_ID, -REMOVED));
        StockBalance balance = balance(request.locationId(), PRODUCT_ID, ON_HAND);
        when(stockBalanceRepo.lockAt(request.locationId(), List.of(PRODUCT_ID))).thenReturn(List.of(balance));

        List<StoredMovement> posted = post(request);

        assertThat(balance.getOnHand()).isEqualTo(ON_HAND - REMOVED);
        StockMovement movement = savedMovements().getFirst();
        assertThat(movement.getQtyBase()).isEqualTo(-REMOVED);
        assertThat(movement.getBalanceAfter()).isEqualTo(ON_HAND - REMOVED);
        assertThat(movement.getLocationId()).isEqualTo(request.locationId());
        assertThat(movement.getCreatedBy()).isEqualTo(request.userId());
        assertThat(movement.getCreatedAt()).isEqualTo(NOW);
        assertThat(posted).containsExactly(StoredMovement.from(movement));
        verify(stockMovementRepo).flush();
        assertThat(writtenEvents()).containsExactly(new VersionedEvent(new StockMovementPosted(BUSINESS_ID,
                request.locationId(), PRODUCT_ID, movement.getId(), MovementType.ADJUSTMENT.name(), -REMOVED,
                ON_HAND - REMOVED), balance.getVersion()));
    }

    /**
     * Verifies a product with no balance gets a new one, saved empty and then raised by the movement.
     */
    @Test
    void createsAMissingBalance() {
        PostingRequest request = postingRequest(draft(PRODUCT_ID, QTY));
        when(stockBalanceRepo.lockAt(request.locationId(), List.of(PRODUCT_ID))).thenReturn(List.of());
        when(stockBalanceRepo.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        post(request);

        ArgumentCaptor<List<StockBalance>> created = ArgumentCaptor.captor();
        verify(stockBalanceRepo).saveAll(created.capture());
        assertThat(created.getValue()).singleElement().satisfies(balance -> {
            assertThat(balance.getLocationId()).isEqualTo(request.locationId());
            assertThat(balance.getProductId()).isEqualTo(PRODUCT_ID);
            assertThat(balance.getOnHand()).isEqualTo(QTY);
        });
        assertThat(savedMovements().getFirst().getBalanceAfter()).isEqualTo(QTY);
    }

    /**
     * Verifies every missing balance is created in one {@code saveAll} call, so Hibernate can batch the inserts.
     */
    @Test
    void createsAllMissingBalancesInOneSave() {
        PostingRequest request = postingRequest(draft(PRODUCT_ID, QTY), draft(OTHER_PRODUCT_ID, QTY));
        when(stockBalanceRepo.lockAt(request.locationId(), List.of(PRODUCT_ID, OTHER_PRODUCT_ID)))
                .thenReturn(List.of());
        when(stockBalanceRepo.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        List<StoredMovement> posted = post(request);

        ArgumentCaptor<List<StockBalance>> created = ArgumentCaptor.captor();
        verify(stockBalanceRepo).saveAll(created.capture());
        assertThat(created.getValue()).extracting(StockBalance::getProductId)
                .containsExactly(PRODUCT_ID, OTHER_PRODUCT_ID);
        assertThat(posted).extracting(StoredMovement::balanceAfter).containsExactly(QTY, QTY);
    }

    /**
     * Verifies a removal of exactly what is held is allowed and leaves nothing.
     */
    @Test
    void allowsRemovingEverything() {
        PostingRequest request = postingRequest(draft(PRODUCT_ID, -ON_HAND));
        when(stockBalanceRepo.lockAt(request.locationId(), List.of(PRODUCT_ID)))
                .thenReturn(List.of(balance(request.locationId(), PRODUCT_ID, ON_HAND)));

        post(request);

        assertThat(savedMovements().getFirst().getBalanceAfter()).isEqualTo(NO_STOCK);
    }

    /**
     * Verifies a removal of more than is held fails with {@code CONFLICT} naming what is available and what is
     * missing, and nothing is saved or written.
     */
    @Test
    void refusesNegativeStock() {
        PostingRequest request = postingRequest(draft(PRODUCT_ID, -(ON_HAND + 1)));
        StockBalance balance = balance(request.locationId(), PRODUCT_ID, ON_HAND);
        when(stockBalanceRepo.lockAt(request.locationId(), List.of(PRODUCT_ID))).thenReturn(List.of(balance));

        Throwable thrown = catchThrowable(() -> post(request));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_INSUFFICIENT_STOCK, ON_HAND, PRODUCT_ID,
                request.locationId(), 1));
        assertThat(balance.getOnHand()).isEqualTo(ON_HAND);
        verify(stockMovementRepo, never()).saveAll(any());
        verify(outboxWriter, never()).writeAll(any());
    }

    /**
     * Verifies several products at one location are locked with one query and their events written in one batch.
     */
    @Test
    void postsSeveralProductsInOneBatch() {
        PostingRequest request = postingRequest(draft(PRODUCT_ID, QTY), draft(OTHER_PRODUCT_ID, QTY));
        when(stockBalanceRepo.lockAt(request.locationId(), List.of(PRODUCT_ID, OTHER_PRODUCT_ID)))
                .thenReturn(List.of(balance(request.locationId(), PRODUCT_ID, ON_HAND)));
        when(stockBalanceRepo.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        List<StoredMovement> posted = post(request);

        assertThat(posted).extracting(StoredMovement::productId).containsExactly(PRODUCT_ID, OTHER_PRODUCT_ID);
        assertThat(posted).extracting(StoredMovement::balanceAfter).containsExactly(ON_HAND + QTY, QTY);
        assertThat(writtenEvents()).hasSize(2);
        verify(stockBalanceRepo).lockAt(any(), any());
    }

    /**
     * Verifies a clash on the reversal index becomes {@code CONFLICT} naming the movement the request reverses, even
     * when that is not the first draft.
     */
    @Test
    void reportsAMovementReversedAlready() {
        UUID reversedId = Ids.newId();
        PostingRequest request = postingRequest(draft(OTHER_PRODUCT_ID, QTY), draft(PRODUCT_ID, reversedId));
        doThrow(violation(UX_STOCK_MOVEMENT_REVERSES)).when(stockMovementRepo).flush();
        stubLockedBalances(request);

        Throwable thrown = catchThrowable(() -> post(request));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_ALREADY_REVERSED, reversedId));
        verify(outboxWriter, never()).writeAll(any());
    }

    /**
     * Verifies a clash on the balance index, from a concurrent first posting, becomes {@code CONFLICT} asking the
     * caller to try again.
     */
    @Test
    void reportsABalanceCreatedByAnotherRequest() {
        PostingRequest request = postingRequest(draft(PRODUCT_ID, QTY));
        doThrow(violation(UX_STOCK_BALANCE_LOCATION_PRODUCT)).when(stockMovementRepo).flush();
        stubLockedBalances(request);

        Throwable thrown = catchThrowable(() -> post(request));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_BALANCE_BUSY, request.locationId()));
    }

    /**
     * Verifies any other integrity violation is rethrown untouched, and so is a reversal-index clash when no draft
     * reverses anything.
     */
    @Test
    void rethrowsOtherViolations() {
        PostingRequest request = postingRequest(draft(PRODUCT_ID, QTY));
        DataIntegrityViolationException other = violation(OTHER_CONSTRAINT);
        doThrow(other).when(stockMovementRepo).flush();
        stubLockedBalances(request);

        Throwable thrown = catchThrowable(() -> post(request));

        assertThat(thrown).isSameAs(other);

        DataIntegrityViolationException unexplained = violation(UX_STOCK_MOVEMENT_REVERSES);
        doThrow(unexplained).when(stockMovementRepo).flush();

        assertThat(catchThrowable(() -> post(request))).isSameAs(unexplained);
    }

    /**
     * Runs {@code request} in the test business's tenant scope.
     *
     * @param request the request
     * @return the posted movements
     */
    private List<StoredMovement> post(PostingRequest request) {
        return TenantContext.callAs(TenantId.of(BUSINESS_ID), () -> stockLedger.post(request));
    }

    /**
     * Makes the lock query return an empty balance for each of {@code request}'s products, and saving return it.
     *
     * @param request the request
     */
    private void stubLockedBalances(PostingRequest request) {
        List<UUID> productIds = request.drafts().stream().map(MovementDraft::productId).toList();
        when(stockBalanceRepo.lockAt(request.locationId(), productIds)).thenReturn(productIds.stream()
                .map(productId -> balance(request.locationId(), productId, ON_HAND)).toList());
    }

    /**
     * Returns the movements the ledger handed to {@code saveAll}.
     *
     * @return the movements
     */
    private List<StockMovement> savedMovements() {
        ArgumentCaptor<List<StockMovement>> saved = ArgumentCaptor.captor();
        verify(stockMovementRepo).saveAll(saved.capture());
        return saved.getValue();
    }

    /**
     * Returns the events the ledger handed to {@code writeAll}.
     *
     * @return the events with their versions
     */
    private List<VersionedEvent> writtenEvents() {
        ArgumentCaptor<List<VersionedEvent>> written = ArgumentCaptor.captor();
        verify(outboxWriter).writeAll(written.capture());
        return written.getValue();
    }

    /**
     * Builds a balance of {@code productId} at {@code locationId} holding {@code onHand}.
     *
     * @param locationId the location
     * @param productId  the product
     * @param onHand     the quantity held
     * @return the balance
     */
    private static StockBalance balance(UUID locationId, UUID productId, long onHand) {
        StockBalance balance = new StockBalance(Ids.newId(), BUSINESS_ID, locationId, productId);
        balance.apply(onHand);
        return balance;
    }

    /**
     * Builds the violation Spring reports when MySQL names {@code constraint} in a duplicate-key error.
     *
     * @param constraint the constraint's name
     * @return the violation
     */
    private static DataIntegrityViolationException violation(String constraint) {
        String message = String.format(MYSQL_DUPLICATE_KEY, constraint);
        return new DataIntegrityViolationException(message,
                new SQLIntegrityConstraintViolationException(message, SQL_STATE_CONSTRAINT, MYSQL_DUPLICATE_KEY_CODE));
    }

    /**
     * Asserts {@code thrown} is a {@code CrateoException} with {@code code} and {@code detail}.
     *
     * @param thrown what the call threw
     * @param code   the expected error code
     * @param detail the expected detail
     */
    private static void assertFailure(Throwable thrown, CommonErrorCode code, String detail) {
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(code);
    }
}
