package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.core.StockTestFixtures.ON_HAND;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.entity.StockBalance;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StoredBalance.from}: the balance row's values reach the stored form.
 */
class StoredBalanceTest {

    /**
     * Verifies the stored form carries the row's ID, location, product, on-hand and reserved.
     */
    @Test
    void fromBalance() {
        UUID locationId = Ids.newId();
        UUID productId = Ids.newId();
        StockBalance balance = new StockBalance(Ids.newId(), Ids.newId(), locationId, productId);
        balance.apply(ON_HAND);

        StoredBalance stored = StoredBalance.from(balance);

        assertThat(stored).isEqualTo(new StoredBalance(balance.getId(), locationId, productId, ON_HAND, 0));
    }
}
