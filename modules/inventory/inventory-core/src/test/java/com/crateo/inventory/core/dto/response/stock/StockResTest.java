package com.crateo.inventory.core.dto.response.stock;

import static com.crateo.inventory.core.StockTestFixtures.ON_HAND;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.StockTestFixtures.draft;
import static com.crateo.inventory.core.StockTestFixtures.movement;
import static com.crateo.inventory.core.StockTestFixtures.postingRequest;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.model.stock.MovementDraft;
import com.crateo.inventory.core.model.stock.StoredBalance;
import com.crateo.inventory.core.model.stock.StoredMovement;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code BalanceRes.from} and {@code MovementRes.from}: every field of the stored view reaches the
 * body, the available quantity is on-hand less reserved, and the cost only when it may be shown.
 */
class StockResTest {

    private static final UUID LOCATION_ID = Ids.newId();
    private static final UUID PRODUCT_ID = Ids.newId();
    private static final long RESERVED = QTY;

    /**
     * Verifies the body carries the IDs and quantities and works {@code available} out as on-hand less reserved.
     */
    @Test
    void balanceBody() {
        StoredBalance stored = new StoredBalance(Ids.newId(), LOCATION_ID, PRODUCT_ID, ON_HAND, RESERVED);

        BalanceRes response = BalanceRes.from(stored);

        assertThat(response).isEqualTo(new BalanceRes(PRODUCT_ID, LOCATION_ID, ON_HAND, RESERVED, ON_HAND - RESERVED));
    }

    /**
     * Verifies the body carries every field of the movement, and the cost when it may be shown.
     */
    @Test
    void movementBodyWithCost() {
        StoredMovement stored = stored();

        MovementRes response = MovementRes.from(stored, true);

        assertThat(response).isEqualTo(new MovementRes(stored.id(), stored.locationId(), stored.productId(),
                stored.type(), stored.qtyBase(), stored.enteredUnitId(), stored.enteredQty(), stored.unitCost(),
                stored.reason(), stored.reversesId(), stored.balanceAfter(), stored.createdBy(),
                stored.createdAt()));
    }

    /**
     * Verifies the body leaves the cost out when it may not be shown, and keeps everything else.
     */
    @Test
    void movementBodyWithoutCost() {
        StoredMovement stored = stored();

        MovementRes response = MovementRes.from(stored, false);

        assertThat(response.unitCost()).isNull();
        assertThat(response.id()).isEqualTo(stored.id());
        assertThat(response.qtyBase()).isEqualTo(stored.qtyBase());
        assertThat(response.balanceAfter()).isEqualTo(stored.balanceAfter());
    }

    /**
     * Builds the stored view of an adjustment of {@code ON_HAND} units.
     *
     * @return the stored movement
     */
    private static StoredMovement stored() {
        MovementDraft draft = draft(PRODUCT_ID, ON_HAND);
        return StoredMovement.from(movement(Ids.newId(), postingRequest(LOCATION_ID, draft), draft, ON_HAND));
    }
}
