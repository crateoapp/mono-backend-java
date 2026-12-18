package com.crateo.inventory.core.service.impl.stock;

import static com.crateo.inventory.core.StockTestFixtures.ON_HAND;
import static com.crateo.inventory.core.StockTestFixtures.draft;
import static com.crateo.inventory.core.StockTestFixtures.movement;
import static com.crateo.inventory.core.StockTestFixtures.postingRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.inventory.core.entity.StockBalance;
import com.crateo.inventory.core.entity.StockMovement;
import com.crateo.inventory.core.model.stock.BalanceQuery;
import com.crateo.inventory.core.model.stock.MovementDraft;
import com.crateo.inventory.core.model.stock.MovementQuery;
import com.crateo.inventory.core.model.stock.PostingRequest;
import com.crateo.inventory.core.model.stock.StoredBalance;
import com.crateo.inventory.core.model.stock.StoredMovement;
import com.crateo.inventory.core.repo.StockBalanceRepo;
import com.crateo.inventory.core.repo.StockMovementRepo;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.IdRange;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;

/**
 * Unit tests for {@code StockQueryServiceImpl}: balances and movements are fetched one row past the page in the
 * cursor's range and mapped to their stored views.
 */
class StockQueryServiceImplTest {

    private static final int PAGE_SIZE = 1;
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID LOCATION_ID = Ids.newId();
    private static final UUID PRODUCT_ID = Ids.newId();

    private final StockBalanceRepo stockBalanceRepo = mock(StockBalanceRepo.class);
    private final StockMovementRepo stockMovementRepo = mock(StockMovementRepo.class);
    private final StockQueryServiceImpl stockQueryServiceImpl =
            new StockQueryServiceImpl(stockBalanceRepo, stockMovementRepo);

    /**
     * Verifies {@code balances} asks for one row more than the page, in the cursor's range for the location and
     * product, and returns a full page with a next cursor.
     */
    @Test
    void balancesReturnsAPage() {
        CursorPageRequest pageRequest = CursorPageRequest.first(PAGE_SIZE);
        IdRange range = IdCursors.bounds(pageRequest);
        List<StockBalance> fetched = List.of(balance(), balance());
        when(stockBalanceRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()), range.lower(),
                range.upper(), LOCATION_ID, PRODUCT_ID)).thenReturn(fetched);

        CursorPage<StoredBalance> page =
                stockQueryServiceImpl.balances(new BalanceQuery(LOCATION_ID, PRODUCT_ID, pageRequest));

        assertThat(page.items()).containsExactly(StoredBalance.from(fetched.getFirst()));
        assertThat(page.nextCursor())
                .isEqualTo(IdCursors.page(fetched, pageRequest, StockBalance::getId).nextCursor());
    }

    /**
     * Verifies {@code balances} without a product passes {@code null} for it and returns the last page empty.
     */
    @Test
    void balancesWithoutProduct() {
        CursorPageRequest pageRequest = CursorPageRequest.first();
        IdRange range = IdCursors.bounds(pageRequest);
        when(stockBalanceRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()), range.lower(),
                range.upper(), LOCATION_ID, null)).thenReturn(List.of());

        CursorPage<StoredBalance> page =
                stockQueryServiceImpl.balances(new BalanceQuery(LOCATION_ID, null, pageRequest));

        assertThat(page.items()).isEmpty();
        assertThat(page.nextCursor()).isNull();
    }

    /**
     * Verifies {@code movements} asks for one row more than the page, in the cursor's range for the location and
     * product, and returns a full page with a next cursor.
     */
    @Test
    void movementsReturnsAPage() {
        CursorPageRequest pageRequest = CursorPageRequest.first(PAGE_SIZE);
        IdRange range = IdCursors.bounds(pageRequest);
        List<StockMovement> fetched = List.of(stored(), stored());
        when(stockMovementRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()),
                range.lower(), range.upper(), LOCATION_ID, PRODUCT_ID)).thenReturn(fetched);

        CursorPage<StoredMovement> page =
                stockQueryServiceImpl.movements(new MovementQuery(LOCATION_ID, PRODUCT_ID, pageRequest));

        assertThat(page.items()).containsExactly(StoredMovement.from(fetched.getFirst()));
        assertThat(page.nextCursor())
                .isEqualTo(IdCursors.page(fetched, pageRequest, StockMovement::getId).nextCursor());
    }

    /**
     * Verifies {@code movements} returns an empty last page when the product has none.
     */
    @Test
    void movementsOfNothing() {
        CursorPageRequest pageRequest = CursorPageRequest.first();
        IdRange range = IdCursors.bounds(pageRequest);
        when(stockMovementRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()),
                range.lower(), range.upper(), LOCATION_ID, PRODUCT_ID)).thenReturn(List.of());

        CursorPage<StoredMovement> page =
                stockQueryServiceImpl.movements(new MovementQuery(LOCATION_ID, PRODUCT_ID, pageRequest));

        assertThat(page.items()).isEmpty();
        assertThat(page.nextCursor()).isNull();
    }

    /**
     * Builds a balance holding {@code ON_HAND} of the product at the location.
     *
     * @return the balance
     */
    private static StockBalance balance() {
        StockBalance balance = new StockBalance(Ids.newId(), BUSINESS_ID, LOCATION_ID, PRODUCT_ID);
        balance.apply(ON_HAND);
        return balance;
    }

    /**
     * Builds a ledger row of {@code ON_HAND} units of the product at the location.
     *
     * @return the movement
     */
    private static StockMovement stored() {
        MovementDraft draft = draft(PRODUCT_ID, ON_HAND);
        PostingRequest request = postingRequest(LOCATION_ID, draft);
        return movement(BUSINESS_ID, request, draft, ON_HAND);
    }
}
