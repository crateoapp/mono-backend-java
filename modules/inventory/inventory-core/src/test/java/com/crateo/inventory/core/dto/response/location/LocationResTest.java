package com.crateo.inventory.core.dto.response.location;

import static com.crateo.inventory.core.InventoryTestFixtures.BRANCH_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.enums.LocationType;
import com.crateo.inventory.core.model.location.StoredLocation;
import com.crateo.platform.contracts.id.Ids;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code LocationRes.from}: every field of the stored location reaches the body.
 */
class LocationResTest {

    /**
     * Verifies the body carries the location's details, state, version and audit fields.
     */
    @Test
    void fromStoredLocation() {
        StoredLocation stored = new StoredLocation(Ids.newId(), BRANCH_NAME, LocationType.BRANCH, false, VERSION, NOW,
                Ids.newId(), NOW.plusSeconds(1), Ids.newId());

        LocationRes response = LocationRes.from(stored);

        assertThat(response).isEqualTo(new LocationRes(stored.id(), BRANCH_NAME, LocationType.BRANCH, false, VERSION,
                NOW, stored.createdBy(), stored.updatedAt(), stored.updatedBy()));
    }
}
