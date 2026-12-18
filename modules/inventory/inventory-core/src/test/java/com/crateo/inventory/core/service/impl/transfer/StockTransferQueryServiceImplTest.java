package com.crateo.inventory.core.service.impl.transfer;

import static com.crateo.inventory.core.TransferTestFixtures.newLine;
import static com.crateo.inventory.core.TransferTestFixtures.transfer;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.DETAIL_TRANSFER_NOT_FOUND;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.inventory.core.entity.StockTransfer;
import com.crateo.inventory.core.enums.TransferStatus;
import com.crateo.inventory.core.model.transfer.StoredTransfer;
import com.crateo.inventory.core.model.transfer.StoredTransferDetail;
import com.crateo.inventory.core.model.transfer.TransferQuery;
import com.crateo.inventory.core.repo.StockTransferRepo;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.IdRange;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;

/**
 * Unit tests for {@code StockTransferQueryServiceImpl}: a transfer is read for a location that sent or received it
 * only, and the list is fetched one row past the page in the cursor's range and mapped to its stored view.
 */
class StockTransferQueryServiceImplTest {

    private static final int PAGE_SIZE = 1;
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID FROM_ID = Ids.newId();
    private static final UUID TO_ID = Ids.newId();

    private final StockTransferRepo stockTransferRepo = mock(StockTransferRepo.class);
    private final StockTransferQueryServiceImpl stockTransferQueryServiceImpl =
            new StockTransferQueryServiceImpl(stockTransferRepo);

    /**
     * Verifies {@code get} returns the transfer with its lines when the repository finds it for the location.
     */
    @Test
    void getReturnsTheTransferWithItsLines() {
        StockTransfer transfer = transfer(BUSINESS_ID, FROM_ID, TO_ID, newLine(Ids.newId()));
        when(stockTransferRepo.findWithLinesAt(transfer.getId(), TO_ID)).thenReturn(Optional.of(transfer));

        StoredTransferDetail detail = stockTransferQueryServiceImpl.get(TO_ID, transfer.getId());

        assertThat(detail).isEqualTo(StoredTransferDetail.from(transfer));
    }

    /**
     * Verifies {@code get} fails with {@code NOT_FOUND} when there is no such transfer for the location, which is
     * also what a transfer of another location looks like.
     */
    @Test
    void getRefusesATransferTheLocationIsNotPartOf() {
        UUID transferId = Ids.newId();
        when(stockTransferRepo.findWithLinesAt(transferId, TO_ID)).thenReturn(Optional.empty());

        Throwable thrown = catchThrowable(() -> stockTransferQueryServiceImpl.get(TO_ID, transferId));

        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(DETAIL_TRANSFER_NOT_FOUND, transferId, TO_ID));
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.NOT_FOUND);
    }

    /**
     * Verifies {@code list} asks for one row more than the page, in the cursor's range for the location and status,
     * and returns a full page with a next cursor.
     */
    @Test
    void listReturnsAPage() {
        CursorPageRequest pageRequest = CursorPageRequest.first(PAGE_SIZE);
        IdRange range = IdCursors.bounds(pageRequest);
        List<StockTransfer> fetched = List.of(transfer(BUSINESS_ID, FROM_ID, TO_ID, newLine(Ids.newId())),
                transfer(BUSINESS_ID, FROM_ID, TO_ID, newLine(Ids.newId())));
        when(stockTransferRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()), range.lower(),
                range.upper(), TO_ID, TransferStatus.SENT.name())).thenReturn(fetched);

        CursorPage<StoredTransfer> page = stockTransferQueryServiceImpl
                .list(new TransferQuery(TO_ID, TransferStatus.SENT, pageRequest));

        assertThat(page.items()).containsExactly(StoredTransfer.from(fetched.getFirst()));
        assertThat(page.nextCursor())
                .isEqualTo(IdCursors.page(fetched, pageRequest, StockTransfer::getId).nextCursor());
    }

    /**
     * Verifies {@code list} without a status passes {@code null} for it and returns the last page empty.
     */
    @Test
    void listWithoutStatus() {
        CursorPageRequest pageRequest = CursorPageRequest.first();
        IdRange range = IdCursors.bounds(pageRequest);
        when(stockTransferRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()), range.lower(),
                range.upper(), TO_ID, null)).thenReturn(List.of());

        CursorPage<StoredTransfer> page =
                stockTransferQueryServiceImpl.list(new TransferQuery(TO_ID, null, pageRequest));

        assertThat(page.items()).isEmpty();
        assertThat(page.nextCursor()).isNull();
    }
}
