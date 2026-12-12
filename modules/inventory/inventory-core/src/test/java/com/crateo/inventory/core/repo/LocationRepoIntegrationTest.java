package com.crateo.inventory.core.repo;

import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.constant.LocationConstants.DEFAULT_LOCATION_NAME;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.inventory.core.entity.Location;
import com.crateo.inventory.core.enums.LocationType;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.hibernate.PropertyValueException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs {@code LocationRepo} against the real inventory schema: the round trip, tenant isolation, the per-business
 * unique name, and the active-ID lookup. Starting the database also validates the {@code Location} mapping against
 * changeSet {@code inventory-001-create-location}.
 */
@Tag(INTEGRATION)
class LocationRepoIntegrationTest {

    /** {@code DEFAULT_LOCATION_NAME} in another case, which the schema's {@code _ai_ci} collation treats as equal. */
    private static final String DEFAULT_NAME_OTHER_CASE = "main WAREHOUSE";
    private static final long NEW_VERSION = 0L;
    private static final long TWO_LOCATIONS = 2L;
    private static final String SECOND_LOCATION_NAME = "Ikeja shop";
    private static final String DEACTIVATE_JPQL = "UPDATE Location l SET l.active = FALSE WHERE l.id = :id";
    private static final String PARAM_ID = "id";

    private final ModuleDatabase moduleDatabase = InventoryDatabase.get();
    private final LocationRepo locationRepo = moduleDatabase.repository(LocationRepo.class);

    private final UUID businessId = Ids.newId();
    private final UUID otherBusinessId = Ids.newId();
    private final UUID createdBy = Ids.newId();

    /**
     * Empties the inventory tables, so each test starts from a known state.
     */
    @BeforeEach
    void emptyTables() {
        moduleDatabase.deleteAll();
    }

    /**
     * Verifies a location saved in its business's scope, as {@code LocalInventoryCommandApi} runs it, reads back with
     * every column intact, {@code active} included.
     */
    @Test
    void saveInTenantScopeRoundTrips() {
        UUID id = Ids.newId();
        save(businessId, location(id, businessId, DEFAULT_LOCATION_NAME));

        Location found = moduleDatabase.inTransaction(() -> locationRepo.findById(id)).orElseThrow();

        assertThat(found.getId()).isEqualTo(id);
        assertThat(found.getBusinessId()).isEqualTo(businessId);
        assertThat(found.getName()).isEqualTo(DEFAULT_LOCATION_NAME);
        assertThat(found.getType()).isEqualTo(LocationType.WAREHOUSE);
        assertThat(found.isActive()).isTrue();
        assertThat(found.getCreatedBy()).isEqualTo(createdBy);
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
        assertThat(found.getUpdatedAt()).isEqualTo(NOW);
        assertThat(found.getVersion()).isEqualTo(NEW_VERSION);
    }

    /**
     * Verifies a tenant scope sees only its own business's locations, by ID and in a listing.
     */
    @Test
    void tenantScopeSeesOnlyItsBusiness() {
        UUID id = Ids.newId();
        UUID otherId = Ids.newId();
        save(businessId, location(id, businessId, DEFAULT_LOCATION_NAME));
        save(otherBusinessId, location(otherId, otherBusinessId, DEFAULT_LOCATION_NAME));

        List<Location> all = moduleDatabase.inTransaction(TenantId.of(businessId), locationRepo::findAll);
        Optional<Location> other = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> locationRepo.findById(otherId));

        assertThat(all).extracting(Location::getId).containsExactly(id);
        assertThat(other).isEmpty();
    }

    /**
     * Verifies a save in one business's scope can't create a location for another business.
     */
    @Test
    void saveInTenantScopeRefusesAnotherBusiness() {
        UUID id = Ids.newId();

        Throwable thrown = catchThrowable(() -> save(businessId, location(id, otherBusinessId, DEFAULT_LOCATION_NAME)));

        assertThat(thrown).satisfiesAnyOf(
                e -> assertThat(e).isInstanceOf(PropertyValueException.class),
                e -> assertThat(e).hasRootCauseInstanceOf(PropertyValueException.class));
        assertThat(moduleDatabase.inTransaction(() -> locationRepo.findById(id))).isEmpty();
    }

    /**
     * Verifies a business can't have two locations with the same name, ignoring case, so a second
     * {@code Main warehouse} is refused by {@code ux_location_business_name}.
     */
    @Test
    void nameIsUniquePerBusinessIgnoringCase() {
        save(businessId, location(Ids.newId(), businessId, DEFAULT_LOCATION_NAME));

        Throwable thrown = catchThrowable(
                () -> save(businessId, location(Ids.newId(), businessId, DEFAULT_NAME_OTHER_CASE)));

        assertThat(thrown).hasRootCauseInstanceOf(SQLIntegrityConstraintViolationException.class);
    }

    /**
     * Verifies two businesses may each have a location of the same name.
     */
    @Test
    void sameNameIsAllowedInAnotherBusiness() {
        save(businessId, location(Ids.newId(), businessId, DEFAULT_LOCATION_NAME));
        save(otherBusinessId, location(Ids.newId(), otherBusinessId, DEFAULT_LOCATION_NAME));

        long count = moduleDatabase.inTransaction(locationRepo::count);

        assertThat(count).isEqualTo(TWO_LOCATIONS);
    }

    /**
     * Verifies {@code findActiveIds} in a business's scope returns only that business's active locations among the
     * asked-for IDs, leaving out an inactive one, another business's, and an unknown ID.
     */
    @Test
    void findActiveIdsReturnsOnlyThisBusinessActiveLocations() {
        UUID activeId = Ids.newId();
        UUID inactiveId = Ids.newId();
        UUID otherId = Ids.newId();
        save(businessId, location(activeId, businessId, DEFAULT_LOCATION_NAME));
        save(businessId, location(inactiveId, businessId, SECOND_LOCATION_NAME));
        save(otherBusinessId, location(otherId, otherBusinessId, DEFAULT_LOCATION_NAME));
        deactivate(inactiveId);

        Set<UUID> found = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> locationRepo.findActiveIds(Set.of(activeId, inactiveId, otherId, Ids.newId())));

        assertThat(found).containsExactly(activeId);
    }

    /**
     * Builds a warehouse of {@code business} named {@code name}, created by this test's user at {@code NOW}.
     *
     * @param id       the location's ID
     * @param business the business it belongs to
     * @param name     the name
     * @return the location
     */
    private Location location(UUID id, UUID business, String name) {
        return new Location(id, NOW, createdBy, business, LocationType.WAREHOUSE, name);
    }

    /**
     * Saves {@code location} in {@code scope}'s tenant scope and flushes, so constraint failures surface here.
     *
     * @param scope    the business whose scope the save runs in
     * @param location the location
     * @return the saved location
     */
    private Location save(UUID scope, Location location) {
        return moduleDatabase.inTransaction(TenantId.of(scope), () -> locationRepo.saveAndFlush(location));
    }

    /**
     * Marks location {@code locationId} inactive; no entity method does this yet.
     *
     * @param locationId the location
     */
    private void deactivate(UUID locationId) {
        moduleDatabase.execute(DEACTIVATE_JPQL, Map.of(PARAM_ID, locationId));
    }
}
