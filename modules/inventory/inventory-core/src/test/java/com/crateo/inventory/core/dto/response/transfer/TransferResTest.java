package com.crateo.inventory.core.dto.response.transfer;

import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.StockTestFixtures.UNIT_COST;
import static com.crateo.inventory.core.TransferTestFixtures.NOTE;
import static com.crateo.inventory.core.TransferTestFixtures.SENT_BASE;
import static com.crateo.inventory.core.TransferTestFixtures.newLine;
import static com.crateo.inventory.core.TransferTestFixtures.transfer;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.entity.StockTransfer;
import com.crateo.inventory.core.enums.TransferStatus;
import com.crateo.inventory.core.model.transfer.StoredTransfer;
import com.crateo.inventory.core.model.transfer.StoredTransferDetail;
import com.crateo.inventory.core.model.transfer.StoredTransferLine;
import com.crateo.platform.contracts.id.Ids;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the transfer response bodies: what each carries, and that costs are left out when they may not be
 * shown.
 */
class TransferResTest {

    private static final UUID PRODUCT_ID = Ids.newId();

    private final StockTransfer transfer = transfer(Ids.newId(), Ids.newId(), Ids.newId(), newLine(PRODUCT_ID));
    private final StoredTransfer storedTransfer = StoredTransfer.from(transfer);

    /**
     * Verifies the body carries every field of the stored transfer.
     */
    @Test
    void transferBody() {
        TransferRes response = TransferRes.from(storedTransfer);

        assertThat(response).isEqualTo(new TransferRes(transfer.getId(), transfer.getFromLocationId(),
                transfer.getToLocationId(), TransferStatus.SENT, NOTE, transfer.getSentBy(), NOW, null, null));
    }

    /**
     * Verifies the line body carries the quantities and the cost when it may be shown.
     */
    @Test
    void lineBodyWithCost() {
        StoredTransferLine stored = StoredTransferLine.from(transfer.getLines().getFirst());

        TransferLineRes response = TransferLineRes.from(stored, true);

        assertThat(response).isEqualTo(new TransferLineRes(stored.id(), PRODUCT_ID, stored.enteredUnitId(),
                stored.enteredQty(), SENT_BASE, null, UNIT_COST));
    }

    /**
     * Verifies the line body leaves the cost out when it may not be shown, and keeps everything else.
     */
    @Test
    void lineBodyWithoutCost() {
        transfer.markReceived(Ids.newId(), NOW, Map.of(PRODUCT_ID, SENT_BASE - 1));
        StoredTransferLine stored = StoredTransferLine.from(transfer.getLines().getFirst());

        TransferLineRes response = TransferLineRes.from(stored, false);

        assertThat(response.unitCost()).isNull();
        assertThat(response.qtyBaseReceived()).isEqualTo(SENT_BASE - 1);
        assertThat(response.id()).isEqualTo(stored.id());
    }

    /**
     * Verifies the detail body holds the transfer and its lines, with costs only when they may be shown.
     */
    @Test
    void detailBody() {
        StoredTransferDetail stored = StoredTransferDetail.from(transfer);

        TransferDetailRes withCost = TransferDetailRes.from(stored, true);
        TransferDetailRes withoutCost = TransferDetailRes.from(stored, false);

        assertThat(withCost.transfer()).isEqualTo(TransferRes.from(storedTransfer));
        assertThat(withCost.lines()).singleElement().extracting(TransferLineRes::unitCost).isEqualTo(UNIT_COST);
        assertThat(withoutCost.lines()).singleElement().extracting(TransferLineRes::unitCost).isNull();
    }
}
