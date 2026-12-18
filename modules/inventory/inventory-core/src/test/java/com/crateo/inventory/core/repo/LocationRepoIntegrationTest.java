package com.crateo.inventory.core.repo;

import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.constant.location.LocationConstants.DEFAULT_LOCATION_NAME;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIGHEST_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.LOWEST_ID;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.inventory.core.entity.Location;
import com.crateo.inventory.core.enums.LocationType;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.test.persistence.ModuleDatabase;
import jakarta.persistence.OptimisticLockException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.hibernate.PropertyValueException;
import org.hibernate.StaleObjectStateException;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.data.domain.Limit;

/**
 * Runs {@code LocationRepo} against the real inventory schema: the round trip, tenant isolation, the per-business
 * unique name ignoring case and accents, changes and their version check, the active-ID lookup and {@code findPage}.
 * Starting the database also validates the {@code Location} mapping against changeSets {@code inventory-001} to
 * {@code inventory-003}.
 */
@Tag(INTEGRATION)
class LocationRepoIntegrationTest {

    /** {@code DEFAULT_LOCATION_NAME} in another case, which the column's {@code _ai_ci} collation treats as equal. */
    private static final String DEFAULT_NAME_OTHER_CASE = "main WAREHOUSE";
    private static final String MIXED_CASE_NAME = "AB Cd";
    private static final String UPPER_CASE_NAME = "AB CD";
    private static final String ACCENTED_NAME = "Café";
    private static final String UNACCENTED_NAME = "Cafe";
    private static final long NEW_VERSION = 0L;
    private static final long CHANGED_VERSION = 1L;
    private static final long TWO_LOCATIONS = 2L;
    private static final int PAGE_SIZE = 10;
    private static final int SMALL_PAGE_SIZE = 2;
    private static final String SECOND_LOCATION_NAME = "Ikeja shop";
    private static final String THIRD_LOCATION_NAME = "Lekki shop";
    private static final Instant LATER = NOW.plusSeconds(60);

    private final ModuleDatabase moduleDatabase = InventoryDatabase.get();
    private final LocationRepo locationRepo = moduleDatabase.repository(LocationRepo.class);

    private final UUID businessId = Ids.newId();
    private final UUID otherBusinessId = Ids.newId();
    private final UUID createdBy = Ids.newId();
    private final UUID updatedBy = Ids.newId();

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
        assertThat(found.getUpdatedBy()).isNull();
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
     * Verifies a business can't have two locations whose names differ only in case or accents, as
     * {@code ux_location_business_name} under the column's {@code utf8mb4_0900_ai_ci} collation refuses the second.
     *
     * @param first  the name saved first
     * @param second the name refused
     */
    @ParameterizedTest
    @MethodSource("equalNames")
    void nameIsUniquePerBusinessIgnoringCaseAndAccents(String first, String second) {
        save(businessId, location(Ids.newId(), businessId, first));

        Throwable thrown = catchThrowable(() -> save(businessId, location(Ids.newId(), businessId, second)));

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
     * Verifies {@code changeDetails} and {@code changeActive} are stored with the user and time, and each flush moves
     * the version on.
     */
    @Test
    void changesArePersistedWithANewVersion() {
        UUID id = Ids.newId();
        save(businessId, location(id, businessId, DEFAULT_LOCATION_NAME));

        moduleDatabase.inTransaction(TenantId.of(businessId), () -> {
            Location location = locationRepo.findById(id).orElseThrow();
            location.changeDetails(SECOND_LOCATION_NAME, LocationType.BRANCH, updatedBy, LATER);
            locationRepo.flush();
            return location;
        });
        Location changed = moduleDatabase.inTransaction(() -> locationRepo.findById(id)).orElseThrow();
        deactivate(id);
        Location deactivated = moduleDatabase.inTransaction(() -> locationRepo.findById(id)).orElseThrow();

        assertThat(changed.getName()).isEqualTo(SECOND_LOCATION_NAME);
        assertThat(changed.getType()).isEqualTo(LocationType.BRANCH);
        assertThat(changed.getUpdatedBy()).isEqualTo(updatedBy);
        assertThat(changed.getUpdatedAt()).isEqualTo(LATER);
        assertThat(changed.getVersion()).isEqualTo(CHANGED_VERSION);
        assertThat(deactivated.isActive()).isFalse();
        assertThat(deactivated.getVersion()).isEqualTo(CHANGED_VERSION + 1);
    }

    /**
     * Verifies a change made on a copy read before another change was saved is refused by the version check.
     */
    @Test
    void staleChangeIsRefused() {
        UUID id = Ids.newId();
        save(businessId, location(id, businessId, DEFAULT_LOCATION_NAME));
        Location stale = moduleDatabase.inTransaction(() -> locationRepo.findById(id)).orElseThrow();
        deactivate(id);
        stale.changeDetails(SECOND_LOCATION_NAME, LocationType.BRANCH, updatedBy, LATER);

        Throwable thrown = catchThrowable(() -> save(businessId, stale));

        assertThat(Stream.iterate(thrown, Objects::nonNull, Throwable::getCause))
                .anyMatch(e -> e instanceof OptimisticLockException || e instanceof StaleObjectStateException);
        Location stored = moduleDatabase.inTransaction(() -> locationRepo.findById(id)).orElseThrow();
        assertThat(stored.getName()).isEqualTo(DEFAULT_LOCATION_NAME);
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
     * Verifies {@code findActiveStatus} says whether this business's location is active, and is empty for an unknown
     * ID or another business's location.
     */
    @Test
    void findActiveStatusSaysWhetherTheLocationIsActive() {
        UUID activeId = Ids.newId();
        UUID inactiveId = Ids.newId();
        UUID otherId = Ids.newId();
        save(businessId, location(activeId, businessId, DEFAULT_LOCATION_NAME));
        save(businessId, location(inactiveId, businessId, SECOND_LOCATION_NAME));
        save(otherBusinessId, location(otherId, otherBusinessId, DEFAULT_LOCATION_NAME));
        deactivate(inactiveId);

        assertThat(statusOf(activeId)).contains(true);
        assertThat(statusOf(inactiveId)).contains(false);
        assertThat(statusOf(otherId)).isEmpty();
        assertThat(statusOf(Ids.newId())).isEmpty();
    }

    /**
     * Verifies {@code findPage} without filters returns only this business's locations, in ID order either way.
     */
    @Test
    void findPageSortsThisBusinessLocationsById() {
        List<UUID> ids = saveThreeLocations();

        List<UUID> ascending = findPage(SortDirection.ASC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, null, null);
        List<UUID> descending = findPage(SortDirection.DESC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, null, null);

        assertThat(ascending).containsExactlyElementsOf(ids);
        assertThat(descending).containsExactlyElementsOf(ids.reversed());
    }

    /**
     * Verifies {@code findPage} leaves out both bounds and stops at the limit.
     */
    @Test
    void findPageKeepsInsideTheBoundsAndLimit() {
        List<UUID> ids = saveThreeLocations();

        List<UUID> between = findPage(SortDirection.ASC, PAGE_SIZE, ids.getFirst(), ids.getLast(), null, null);
        List<UUID> limited = findPage(SortDirection.ASC, SMALL_PAGE_SIZE, LOWEST_ID, HIGHEST_ID, null, null);

        assertThat(between).containsExactly(ids.get(1));
        assertThat(limited).containsExactlyElementsOf(ids.subList(0, SMALL_PAGE_SIZE));
    }

    /**
     * Verifies {@code findPage} filters by state and by type.
     */
    @Test
    void findPageFiltersByStateAndType() {
        List<UUID> ids = saveThreeLocations();

        List<UUID> inactive = findPage(SortDirection.ASC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, false, null);
        List<UUID> active = findPage(SortDirection.ASC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, true, null);
        List<UUID> branches = findPage(SortDirection.ASC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, null,
                LocationType.BRANCH.name());
        List<UUID> activeWarehouses = findPage(SortDirection.ASC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, true,
                LocationType.WAREHOUSE.name());

        assertThat(inactive).containsExactly(ids.get(1));
        assertThat(active).containsExactly(ids.getFirst(), ids.getLast());
        assertThat(branches).containsExactly(ids.get(1), ids.getLast());
        assertThat(activeWarehouses).containsExactly(ids.getFirst());
    }

    /**
     * Names that differ only in case or accents, which the column's collation treats as equal.
     *
     * @return pairs of a saved name and a clashing one
     */
    static Stream<Arguments> equalNames() {
        return Stream.of(
                Arguments.of(DEFAULT_LOCATION_NAME, DEFAULT_NAME_OTHER_CASE),
                Arguments.of(MIXED_CASE_NAME, UPPER_CASE_NAME),
                Arguments.of(ACCENTED_NAME, UNACCENTED_NAME));
    }

    /**
     * Saves, in ID order, an active warehouse, an inactive branch and an active branch for this business, and a
     * warehouse for another business.
     *
     * @return this business's location IDs in ascending order
     */
    private List<UUID> saveThreeLocations() {
        List<UUID> ids = List.of(Ids.newId(), Ids.newId(), Ids.newId());
        save(businessId, location(ids.getFirst(), businessId, LocationType.WAREHOUSE, DEFAULT_LOCATION_NAME));
        save(businessId, location(ids.get(1), businessId, LocationType.BRANCH, SECOND_LOCATION_NAME));
        save(businessId, location(ids.getLast(), businessId, LocationType.BRANCH, THIRD_LOCATION_NAME));
        save(otherBusinessId, location(Ids.newId(), otherBusinessId, DEFAULT_LOCATION_NAME));
        deactivate(ids.get(1));
        return ids;
    }

    /**
     * Runs {@code findPage} in this business's scope.
     *
     * @param direction the sort direction
     * @param size      the most rows to return
     * @param lower     the exclusive lower ID bound
     * @param upper     the exclusive upper ID bound
     * @param active    the state to keep, or {@code null} for both
     * @param type      the type name to keep, or {@code null} for both
     * @return the IDs found, in order
     */
    private List<UUID> findPage(
            SortDirection direction,
            int size,
            UUID lower,
            UUID upper,
            @Nullable Boolean active,
            @Nullable String type
    ) {
        CursorPageRequest pageRequest = new CursorPageRequest(null, size, direction);
        List<Location> found = moduleDatabase.inTransaction(TenantId.of(businessId), () -> locationRepo.findPage(
                IdCursors.sort(pageRequest), Limit.of(size), lower, upper, active, type));
        return found.stream().map(Location::getId).toList();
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
        return location(id, business, LocationType.WAREHOUSE, name);
    }

    /**
     * Builds a location of {@code business} of {@code type} named {@code name}, created by this test's user at
     * {@code NOW}.
     *
     * @param id       the location's ID
     * @param business the business it belongs to
     * @param type     a warehouse or a branch
     * @param name     the name
     * @return the location
     */
    private Location location(UUID id, UUID business, LocationType type, String name) {
        return new Location(id, NOW, createdBy, business, type, name);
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
     * Reads the active flag of {@code locationId} in this business's scope.
     *
     * @param locationId the location
     * @return the flag, or empty when this business has no such location
     */
    private Optional<Boolean> statusOf(UUID locationId) {
        return moduleDatabase.inTransaction(TenantId.of(businessId), () -> locationRepo.findActiveStatus(locationId));
    }

    /**
     * Marks location {@code locationId} of this business inactive with {@code changeActive}, by this test's updater.
     *
     * @param locationId the location
     */
    private void deactivate(UUID locationId) {
        moduleDatabase.inTransaction(TenantId.of(businessId), () -> {
            Location location = locationRepo.findById(locationId).orElseThrow();
            location.changeActive(false, updatedBy, LATER);
            locationRepo.flush();
            return location;
        });
    }
}
