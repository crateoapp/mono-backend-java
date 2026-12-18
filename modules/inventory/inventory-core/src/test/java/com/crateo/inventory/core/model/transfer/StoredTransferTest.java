package com.crateo.inventory.core.model.transfer;

import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.StockTestFixtures.UNIT_COST;
import static com.crateo.inventory.core.TransferTestFixtures.NOTE;
import static com.crateo.inventory.core.TransferTestFixtures.SENT_BASE;
import static com.crateo.inventory.core.TransferTestFixtures.SENT_PACKS;
import static com.crateo.inventory.core.TransferTestFixtures.newLine;
import static com.crateo.inventory.core.TransferTestFixtures.transfer;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.entity.StockTransfer;
import com.crateo.inventory.core.entity.StockTransferLine;
import com.crateo.inventory.core.enums.TransferStatus;
import com.crateo.platform.contracts.id.Ids;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StoredTransfer}, {@code StoredTransferLine} and {@code StoredTransferDetail}: what each
 * carries from the entity.
 */
class StoredTransferTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID FROM_ID = Ids.newId();
    private static final UUID TO_ID = Ids.newId();
    private static final UUID RECEIVER_ID = Ids.newId();
    private static final Instant RECEIVED_AT = NOW.plusSeconds(60L);

    /**
     * Verifies the stored header of a transfer in transit carries its values and no receipt.
     */
    @Test
    void headerInTransit() {
        StockTransfer transfer = transfer(BUSINESS_ID, FROM_ID, TO_ID, newLine(Ids.newId()));

        StoredTransfer stored = StoredTransfer.from(transfer);

        assertThat(stored).isEqualTo(new StoredTransfer(transfer.getId(), FROM_ID, TO_ID, TransferStatus.SENT, NOTE,
                transfer.getSentBy(), NOW, null, null));
    }

    /**
     * Verifies the stored header of a received transfer carries who received it and when.
     */
    @Test
    void headerReceived() {
        StockTransfer transfer = transfer(BUSINESS_ID, FROM_ID, TO_ID, newLine(Ids.newId()));
        transfer.markReceived(RECEIVER_ID, RECEIVED_AT, Map.of());

        StoredTransfer stored = StoredTransfer.from(transfer);

        assertThat(stored.status()).isEqualTo(TransferStatus.RECEIVED);
        assertThat(stored.receivedBy()).isEqualTo(RECEIVER_ID);
        assertThat(stored.receivedAt()).isEqualTo(RECEIVED_AT);
    }

    /**
     * Verifies the stored line carries its quantities and cost, with nothing received while in transit.
     */
    @Test
    void lineInTransit() {
        UUID productId = Ids.newId();
        StockTransfer transfer = transfer(BUSINESS_ID, FROM_ID, TO_ID, newLine(productId));
        StockTransferLine line = transfer.getLines().getFirst();

        StoredTransferLine stored = StoredTransferLine.from(line);

        assertThat(stored).isEqualTo(new StoredTransferLine(line.getId(), productId, line.getEnteredUnitId(),
                SENT_PACKS, SENT_BASE, null, UNIT_COST));
    }

    /**
     * Verifies the stored line carries what arrived.
     */
    @Test
    void lineReceived() {
        UUID productId = Ids.newId();
        StockTransfer transfer = transfer(BUSINESS_ID, FROM_ID, TO_ID, newLine(productId));
        transfer.markReceived(RECEIVER_ID, RECEIVED_AT, Map.of(productId, SENT_BASE - 1));

        StoredTransferLine stored = StoredTransferLine.from(transfer.getLines().getFirst());

        assertThat(stored.qtyBaseReceived()).isEqualTo(SENT_BASE - 1);
    }

    /**
     * Verifies the detail holds the header and every line, sorted by line ID.
     */
    @Test
    void detailSortsTheLinesById() {
        StockTransfer transfer = transfer(BUSINESS_ID, FROM_ID, TO_ID, newLine(Ids.newId()), newLine(Ids.newId()),
                newLine(Ids.newId()));

        StoredTransferDetail detail = StoredTransferDetail.from(transfer);

        List<UUID> expected = transfer.getLines().stream().map(StockTransferLine::getId).sorted().toList();
        assertThat(detail.transfer()).isEqualTo(StoredTransfer.from(transfer));
        assertThat(detail.lines()).extracting(StoredTransferLine::id).containsExactlyElementsOf(expected);
    }
}
