package com.crateo.inventory.core.service.impl.transfer;

import static com.crateo.inventory.core.constant.transfer.TransferConstants.DETAIL_TRANSFER_NOT_FOUND;

import com.crateo.inventory.core.config.InventoryTransactional;
import com.crateo.inventory.core.entity.StockTransfer;
import com.crateo.inventory.core.model.transfer.StoredTransfer;
import com.crateo.inventory.core.model.transfer.StoredTransferDetail;
import com.crateo.inventory.core.model.transfer.TransferQuery;
import com.crateo.inventory.core.repo.StockTransferRepo;
import com.crateo.inventory.core.service.transfer.StockTransferQueryService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.IdRange;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * The {@code StockTransferQueryService} implementation; its behaviour, constraints and method documentation live on
 * the interface.
 */
@Service
public class StockTransferQueryServiceImpl implements StockTransferQueryService {

    private final StockTransferRepo stockTransferRepo;

    /**
     * Creates the service.
     *
     * @param stockTransferRepo the transfer rows
     */
    public StockTransferQueryServiceImpl(StockTransferRepo stockTransferRepo) {
        this.stockTransferRepo = stockTransferRepo;
    }

    @Override
    @InventoryTransactional(readOnly = true)
    public StoredTransferDetail get(UUID locationId, UUID transferId) {
        return stockTransferRepo.findWithLinesAt(transferId, locationId)
                .map(StoredTransferDetail::from)
                .orElseThrow(() -> new CrateoException(CommonErrorCode.NOT_FOUND, String.format(
                        DETAIL_TRANSFER_NOT_FOUND, transferId, locationId)));
    }

    @Override
    @InventoryTransactional(readOnly = true)
    public CursorPage<StoredTransfer> list(TransferQuery query) {
        CursorPageRequest pageRequest = query.pageRequest();
        IdRange range = IdCursors.bounds(pageRequest);
        String status = Objects.isNull(query.status()) ? null : query.status().name();
        List<StockTransfer> fetched = stockTransferRepo.findPage(IdCursors.sort(pageRequest),
                Limit.of(pageRequest.fetchSize()), range.lower(), range.upper(), query.locationId(), status);
        CursorPage<StockTransfer> rows = IdCursors.page(fetched, pageRequest, StockTransfer::getId);
        return CursorPage.of(rows.items().stream().map(StoredTransfer::from).toList(), rows.nextCursor());
    }
}
