package com.crateo.inventory.core.model.location;

import static com.crateo.inventory.core.InventoryTestFixtures.BRANCH_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.branch;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.entity.Location;
import com.crateo.inventory.core.enums.LocationType;
import com.crateo.platform.contracts.id.Ids;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StoredLocation.from}: every field is copied from the entity.
 */
class StoredLocationTest {

    private static final Instant LATER = NOW.plusSeconds(60);

    /**
     * Verifies a location never changed maps with no {@code updatedBy}.
     */
    @Test
    void fromNewLocation() {
        Location location = branch(Ids.newId());

        StoredLocation stored = StoredLocation.from(location);

        assertThat(stored).isEqualTo(new StoredLocation(location.getId(), BRANCH_NAME, LocationType.BRANCH, true,
                VERSION, NOW, location.getCreatedBy(), NOW, null));
    }

    /**
     * Verifies a changed location maps with its new state, the user who changed it and when.
     */
    @Test
    void fromChangedLocation() {
        Location location = branch(Ids.newId());
        UUID updatedBy = Ids.newId();
        location.changeActive(false, updatedBy, LATER);

        StoredLocation stored = StoredLocation.from(location);

        assertThat(stored).isEqualTo(new StoredLocation(location.getId(), BRANCH_NAME, LocationType.BRANCH, false,
                VERSION, NOW, location.getCreatedBy(), LATER, updatedBy));
    }
}
