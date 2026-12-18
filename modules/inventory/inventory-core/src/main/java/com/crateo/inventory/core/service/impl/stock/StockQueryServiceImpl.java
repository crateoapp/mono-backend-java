package com.crateo.inventory.core.service.impl.stock;

import com.crateo.inventory.core.config.InventoryTransactional;
import com.crateo.inventory.core.entity.StockBalance;
import com.crateo.inventory.core.entity.StockMovement;
import com.crateo.inventory.core.model.stock.BalanceQuery;
import com.crateo.inventory.core.model.stock.MovementQuery;
import com.crateo.inventory.core.model.stock.StoredBalance;
import com.crateo.inventory.core.model.stock.StoredMovement;
import com.crateo.inventory.core.repo.StockBalanceRepo;
import com.crateo.inventory.core.repo.StockMovementRepo;
import com.crateo.inventory.core.service.stock.StockQueryService;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.IdRange;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * The {@code StockQueryService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class StockQueryServiceImpl implements StockQueryService {

    private final StockBalanceRepo stockBalanceRepo;
    private final StockMovementRepo stockMovementRepo;

    /**
     * Creates the service.
     *
     * @param stockBalanceRepo  the balance rows
     * @param stockMovementRepo the ledger rows
     */
    public StockQueryServiceImpl(StockBalanceRepo stockBalanceRepo, StockMovementRepo stockMovementRepo) {
        this.stockBalanceRepo = stockBalanceRepo;
        this.stockMovementRepo = stockMovementRepo;
    }

    @Override
    @InventoryTransactional(readOnly = true)
    public CursorPage<StoredBalance> balances(BalanceQuery query) {
        CursorPageRequest pageRequest = query.pageRequest();
        IdRange range = IdCursors.bounds(pageRequest);
        List<StockBalance> fetched = stockBalanceRepo.findPage(IdCursors.sort(pageRequest),
                Limit.of(pageRequest.fetchSize()), range.lower(), range.upper(), query.locationId(),
                query.productId());
        CursorPage<StockBalance> rows = IdCursors.page(fetched, pageRequest, StockBalance::getId);
        return CursorPage.of(rows.items().stream().map(StoredBalance::from).toList(), rows.nextCursor());
    }

    @Override
    @InventoryTransactional(readOnly = true)
    public CursorPage<StoredMovement> movements(MovementQuery query) {
        CursorPageRequest pageRequest = query.pageRequest();
        IdRange range = IdCursors.bounds(pageRequest);
        List<StockMovement> fetched = stockMovementRepo.findPage(IdCursors.sort(pageRequest),
                Limit.of(pageRequest.fetchSize()), range.lower(), range.upper(), query.locationId(),
                query.productId());
        CursorPage<StockMovement> rows = IdCursors.page(fetched, pageRequest, StockMovement::getId);
        return CursorPage.of(rows.items().stream().map(StoredMovement::from).toList(), rows.nextCursor());
    }
}
