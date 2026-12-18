package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.StockTestFixtures.ON_HAND;
import static com.crateo.inventory.core.StockTestFixtures.draft;
import static com.crateo.inventory.core.StockTestFixtures.movement;
import static com.crateo.inventory.core.StockTestFixtures.postingRequest;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.entity.StockMovement;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StoredMovement.from}: every column of the ledger row reaches the stored form.
 */
class StoredMovementTest {

    /**
     * Verifies the stored form carries the row's IDs, quantities, cost, reason, reversal link, balance and audit.
     */
    @Test
    void fromMovement() {
        UUID productId = Ids.newId();
        UUID reversedId = Ids.newId();
        PostingRequest request = postingRequest(draft(productId, reversedId));
        StockMovement movement = movement(Ids.newId(), request, request.drafts().getFirst(), ON_HAND);

        StoredMovement stored = StoredMovement.from(movement);

        MovementDraft draft = request.drafts().getFirst();
        assertThat(stored).isEqualTo(new StoredMovement(movement.getId(), request.locationId(), productId,
                draft.type(), draft.qtyBase(), draft.enteredUnitId(), draft.enteredQty(), draft.unitCost(),
                draft.reason(), reversedId, ON_HAND, request.userId(), NOW));
    }
}
