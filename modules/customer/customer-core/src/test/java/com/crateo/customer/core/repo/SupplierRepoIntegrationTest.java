package com.crateo.customer.core.repo;

import static com.crateo.customer.core.CustomerTestFixtures.NOW;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_ADDRESS;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_EMAIL;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NOTES;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_PHONE;
import static com.crateo.customer.core.CustomerTestFixtures.TIN;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIGHEST_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.LOWEST_ID;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.customer.api.dto.result.SupplierSummary;
import com.crateo.customer.core.entity.Supplier;
import com.crateo.customer.core.model.SupplierDetails;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.LikePatterns;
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
 * Runs {@code SupplierRepo} against the real customer schema: the round trip, tenant isolation, the per-business
 * unique name ignoring case and accents, changes and their version check, the ID lookup and {@code findPage} with its
 * state and name-prefix filters. Starting the database also validates the {@code Supplier} mapping against changeSet
 * {@code customer-004-create-supplier}.
 */
@Tag(INTEGRATION)
class SupplierRepoIntegrationTest {

    private static final String MIXED_CASE_NAME = "AB Cd";
    private static final String UPPER_CASE_NAME = "AB CD";
    private static final String ACCENTED_NAME = "Café";
    private static final String UNACCENTED_NAME = "Cafe";
    private static final String DANA = "Dana Traders";
    private static final String BUA = "Bua Cement";
    private static final String DAN_PREFIX = "dan";
    private static final String PERCENT_NAME = "50% Off Wholesale";
    private static final String PERCENT_PREFIX = "50%";
    private static final String NO_MATCH_PREFIX = "zzz";
    private static final long NEW_VERSION = 0L;
    private static final long CHANGED_VERSION = 1L;
    private static final long TWO_SUPPLIERS = 2L;
    private static final int PAGE_SIZE = 10;
    private static final int SMALL_PAGE_SIZE = 2;
    private static final Instant LATER = NOW.plusSeconds(60);

    private final ModuleDatabase moduleDatabase = CustomerDatabase.get();
    private final SupplierRepo supplierRepo = moduleDatabase.repository(SupplierRepo.class);

    private final UUID businessId = Ids.newId();
    private final UUID otherBusinessId = Ids.newId();
    private final UUID createdBy = Ids.newId();
    private final UUID updatedBy = Ids.newId();

    /**
     * Empties the customer tables, so each test starts from a known state.
     */
    @BeforeEach
    void emptyTables() {
        moduleDatabase.deleteAll();
    }

    /**
     * Verifies a supplier saved in its business's scope reads back with every column intact, {@code active} and the
     * optional details included.
     */
    @Test
    void saveInTenantScopeRoundTrips() {
        UUID id = Ids.newId();
        save(businessId, supplier(id, businessId, fullDetails(SUPPLIER_NAME)));

        Supplier found = moduleDatabase.inTransaction(() -> supplierRepo.findById(id)).orElseThrow();

        assertThat(found.getId()).isEqualTo(id);
        assertThat(found.getBusinessId()).isEqualTo(businessId);
        assertThat(found.getName()).isEqualTo(SUPPLIER_NAME);
        assertThat(found.getPhone()).isEqualTo(SUPPLIER_PHONE);
        assertThat(found.getEmail()).isEqualTo(SUPPLIER_EMAIL);
        assertThat(found.getAddress()).isEqualTo(SUPPLIER_ADDRESS);
        assertThat(found.getTin()).isEqualTo(TIN);
        assertThat(found.getNotes()).isEqualTo(SUPPLIER_NOTES);
        assertThat(found.isActive()).isTrue();
        assertThat(found.getCreatedBy()).isEqualTo(createdBy);
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
        assertThat(found.getUpdatedAt()).isEqualTo(NOW);
        assertThat(found.getUpdatedBy()).isNull();
        assertThat(found.getVersion()).isEqualTo(NEW_VERSION);
    }

    /**
     * Verifies a supplier saved with only a name reads back with the optional details {@code null}.
     */
    @Test
    void saveWithOnlyANameRoundTrips() {
        UUID id = Ids.newId();
        save(businessId, supplier(id, businessId, nameOnly(SUPPLIER_NAME)));

        Supplier found = moduleDatabase.inTransaction(() -> supplierRepo.findById(id)).orElseThrow();

        assertThat(found.getName()).isEqualTo(SUPPLIER_NAME);
        assertThat(found.getPhone()).isNull();
        assertThat(found.getEmail()).isNull();
        assertThat(found.getAddress()).isNull();
        assertThat(found.getTin()).isNull();
        assertThat(found.getNotes()).isNull();
    }

    /**
     * Verifies a tenant scope sees only its own business's suppliers, by ID and in a listing.
     */
    @Test
    void tenantScopeSeesOnlyItsBusiness() {
        UUID id = Ids.newId();
        UUID otherId = Ids.newId();
        save(businessId, supplier(id, businessId, nameOnly(SUPPLIER_NAME)));
        save(otherBusinessId, supplier(otherId, otherBusinessId, nameOnly(SUPPLIER_NAME)));

        List<Supplier> all = moduleDatabase.inTransaction(TenantId.of(businessId), supplierRepo::findAll);
        Optional<Supplier> other = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> supplierRepo.findById(otherId));

        assertThat(all).extracting(Supplier::getId).containsExactly(id);
        assertThat(other).isEmpty();
    }

    /**
     * Verifies a save in one business's scope can't create a supplier for another business.
     */
    @Test
    void saveInTenantScopeRefusesAnotherBusiness() {
        UUID id = Ids.newId();

        Throwable thrown = catchThrowable(
                () -> save(businessId, supplier(id, otherBusinessId, nameOnly(SUPPLIER_NAME))));

        assertThat(thrown).satisfiesAnyOf(
                e -> assertThat(e).isInstanceOf(PropertyValueException.class),
                e -> assertThat(e).hasRootCauseInstanceOf(PropertyValueException.class));
        assertThat(moduleDatabase.inTransaction(() -> supplierRepo.findById(id))).isEmpty();
    }

    /**
     * Verifies a business can't have two suppliers whose names differ only in case or accents, as
     * {@code ux_supplier_business_name} under the column's {@code utf8mb4_0900_ai_ci} collation refuses the second.
     *
     * @param first  the name saved first
     * @param second the name refused
     */
    @ParameterizedTest
    @MethodSource("equalNames")
    void nameIsUniquePerBusinessIgnoringCaseAndAccents(String first, String second) {
        save(businessId, supplier(Ids.newId(), businessId, nameOnly(first)));

        Throwable thrown = catchThrowable(() -> save(businessId, supplier(Ids.newId(), businessId, nameOnly(second))));

        assertThat(thrown).hasRootCauseInstanceOf(SQLIntegrityConstraintViolationException.class);
    }

    /**
     * Verifies two businesses may each have a supplier of the same name.
     */
    @Test
    void sameNameIsAllowedInAnotherBusiness() {
        save(businessId, supplier(Ids.newId(), businessId, nameOnly(SUPPLIER_NAME)));
        save(otherBusinessId, supplier(Ids.newId(), otherBusinessId, nameOnly(SUPPLIER_NAME)));

        long count = moduleDatabase.inTransaction(supplierRepo::count);

        assertThat(count).isEqualTo(TWO_SUPPLIERS);
    }

    /**
     * Verifies {@code changeDetails} and {@code changeActive} are stored with the user and time, and each flush moves
     * the version on.
     */
    @Test
    void changesArePersistedWithANewVersion() {
        UUID id = Ids.newId();
        save(businessId, supplier(id, businessId, fullDetails(SUPPLIER_NAME)));

        moduleDatabase.inTransaction(TenantId.of(businessId), () -> {
            Supplier supplier = supplierRepo.findById(id).orElseThrow();
            supplier.changeDetails(nameOnly(DANA), updatedBy, LATER);
            supplierRepo.flush();
            return supplier;
        });
        Supplier changed = moduleDatabase.inTransaction(() -> supplierRepo.findById(id)).orElseThrow();
        deactivate(id);
        Supplier deactivated = moduleDatabase.inTransaction(() -> supplierRepo.findById(id)).orElseThrow();

        assertThat(changed.getName()).isEqualTo(DANA);
        assertThat(changed.getPhone()).isNull();
        assertThat(changed.getTin()).isNull();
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
        save(businessId, supplier(id, businessId, nameOnly(SUPPLIER_NAME)));
        Supplier stale = moduleDatabase.inTransaction(() -> supplierRepo.findById(id)).orElseThrow();
        deactivate(id);
        stale.changeDetails(nameOnly(DANA), updatedBy, LATER);

        Throwable thrown = catchThrowable(() -> save(businessId, stale));

        assertThat(Stream.iterate(thrown, Objects::nonNull, Throwable::getCause))
                .anyMatch(e -> e instanceof OptimisticLockException || e instanceof StaleObjectStateException);
        Supplier stored = moduleDatabase.inTransaction(() -> supplierRepo.findById(id)).orElseThrow();
        assertThat(stored.getName()).isEqualTo(SUPPLIER_NAME);
    }

    /**
     * Verifies {@code findSummariesByIds} in a business's scope returns that business's suppliers among the asked-for
     * IDs, active or not, leaving out another business's and an unknown ID.
     */
    @Test
    void findSummariesByIdsReturnsOnlyThisBusinessSuppliers() {
        UUID activeId = Ids.newId();
        UUID inactiveId = Ids.newId();
        UUID otherId = Ids.newId();
        save(businessId, supplier(activeId, businessId, nameOnly(SUPPLIER_NAME)));
        save(businessId, supplier(inactiveId, businessId, nameOnly(DANA)));
        save(otherBusinessId, supplier(otherId, otherBusinessId, nameOnly(SUPPLIER_NAME)));
        deactivate(inactiveId);

        List<SupplierSummary> found = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> supplierRepo.findSummariesByIds(Set.of(activeId, inactiveId, otherId, Ids.newId())));

        assertThat(found).containsExactlyInAnyOrder(new SupplierSummary(activeId, SUPPLIER_NAME, true),
                new SupplierSummary(inactiveId, DANA, false));
    }

    /**
     * Verifies {@code findPage} without filters returns only this business's suppliers, in ID order either way.
     */
    @Test
    void findPageSortsThisBusinessSuppliersById() {
        List<UUID> ids = saveThreeSuppliers();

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
        List<UUID> ids = saveThreeSuppliers();

        List<UUID> between = findPage(SortDirection.ASC, PAGE_SIZE, ids.getFirst(), ids.getLast(), null, null);
        List<UUID> limited = findPage(SortDirection.ASC, SMALL_PAGE_SIZE, LOWEST_ID, HIGHEST_ID, null, null);

        assertThat(between).containsExactly(ids.get(1));
        assertThat(limited).containsExactlyElementsOf(ids.subList(0, SMALL_PAGE_SIZE));
    }

    /**
     * Verifies {@code findPage} filters by state.
     */
    @Test
    void findPageFiltersByState() {
        List<UUID> ids = saveThreeSuppliers();

        List<UUID> inactive = findPage(SortDirection.ASC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, false, null);
        List<UUID> active = findPage(SortDirection.ASC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, true, null);

        assertThat(inactive).containsExactly(ids.get(1));
        assertThat(active).containsExactly(ids.getFirst(), ids.getLast());
    }

    /**
     * Verifies {@code findPage} keeps the names that start with a {@code LikePatterns} pattern, ignoring case, and
     * combines the name filter with the state filter.
     */
    @Test
    void findPageFiltersByNamePrefix() {
        List<UUID> ids = saveThreeSuppliers();

        List<UUID> dan = findPage(SortDirection.ASC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, null, DAN_PREFIX);
        List<UUID> activeDan = findPage(SortDirection.ASC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, true, DAN_PREFIX);
        List<UUID> none = findPage(SortDirection.ASC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, null, NO_MATCH_PREFIX);

        assertThat(dan).containsExactly(ids.getFirst(), ids.get(1));
        assertThat(activeDan).containsExactly(ids.getFirst());
        assertThat(none).isEmpty();
    }

    /**
     * Verifies a {@code %} typed in the name prefix matches only a name that has one, not every name.
     */
    @Test
    void findPageTreatsAPercentSignLiterally() {
        UUID percentId = Ids.newId();
        save(businessId, supplier(percentId, businessId, nameOnly(PERCENT_NAME)));
        save(businessId, supplier(Ids.newId(), businessId, nameOnly(SUPPLIER_NAME)));

        List<UUID> found = findPage(SortDirection.ASC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, null, PERCENT_PREFIX);

        assertThat(found).containsExactly(percentId);
    }

    /**
     * Names that differ only in case or accents, which the column's collation treats as equal.
     *
     * @return pairs of a saved name and a clashing one
     */
    static Stream<Arguments> equalNames() {
        return Stream.of(
                Arguments.of(SUPPLIER_NAME, SUPPLIER_NAME.toUpperCase()),
                Arguments.of(MIXED_CASE_NAME, UPPER_CASE_NAME),
                Arguments.of(ACCENTED_NAME, UNACCENTED_NAME));
    }

    /**
     * Saves, in ID order, an active {@code SUPPLIER_NAME}, an inactive {@code DANA} and an active {@code BUA} for this
     * business, and a {@code DANA} for another business.
     *
     * @return this business's supplier IDs in ascending order
     */
    private List<UUID> saveThreeSuppliers() {
        List<UUID> ids = List.of(Ids.newId(), Ids.newId(), Ids.newId());
        save(businessId, supplier(ids.getFirst(), businessId, nameOnly(SUPPLIER_NAME)));
        save(businessId, supplier(ids.get(1), businessId, nameOnly(DANA)));
        save(businessId, supplier(ids.getLast(), businessId, nameOnly(BUA)));
        save(otherBusinessId, supplier(Ids.newId(), otherBusinessId, nameOnly(DANA)));
        deactivate(ids.get(1));
        return ids;
    }

    /**
     * Runs {@code findPage} in this business's scope, building the name pattern as the service does.
     *
     * @param direction  the sort direction
     * @param size       the most rows to return
     * @param lower      the exclusive lower ID bound
     * @param upper      the exclusive upper ID bound
     * @param active     the state to keep, or {@code null} for both
     * @param namePrefix the text a name must start with, or {@code null} for every name
     * @return the IDs found, in order
     */
    private List<UUID> findPage(
            SortDirection direction,
            int size,
            UUID lower,
            UUID upper,
            @Nullable Boolean active,
            @Nullable String namePrefix
    ) {
        CursorPageRequest pageRequest = new CursorPageRequest(null, size, direction);
        String namePattern = Objects.isNull(namePrefix) ? null : LikePatterns.startsWith(namePrefix);
        List<Supplier> found = moduleDatabase.inTransaction(TenantId.of(businessId), () -> supplierRepo.findPage(
                IdCursors.sort(pageRequest), Limit.of(size), lower, upper, active, namePattern));
        return found.stream().map(Supplier::getId).toList();
    }

    /**
     * Builds details of {@code name} with every other value set.
     *
     * @param name the name
     * @return the details
     */
    private static SupplierDetails fullDetails(String name) {
        return new SupplierDetails(name, SUPPLIER_PHONE, SUPPLIER_EMAIL, SUPPLIER_ADDRESS, TIN, SUPPLIER_NOTES);
    }

    /**
     * Builds details of {@code name} alone.
     *
     * @param name the name
     * @return the details
     */
    private static SupplierDetails nameOnly(String name) {
        return new SupplierDetails(name, null, null, null, null, null);
    }

    /**
     * Builds a supplier of {@code business} with {@code details}, created by this test's user at {@code NOW}.
     *
     * @param id       the supplier's ID
     * @param business the business it belongs to
     * @param details  the details
     * @return the supplier
     */
    private Supplier supplier(UUID id, UUID business, SupplierDetails details) {
        return new Supplier(id, NOW, createdBy, business, details);
    }

    /**
     * Saves {@code supplier} in {@code scope}'s tenant scope and flushes, so constraint failures surface here.
     *
     * @param scope    the business whose scope the save runs in
     * @param supplier the supplier
     * @return the saved supplier
     */
    private Supplier save(UUID scope, Supplier supplier) {
        return moduleDatabase.inTransaction(TenantId.of(scope), () -> supplierRepo.saveAndFlush(supplier));
    }

    /**
     * Marks supplier {@code supplierId} of this business inactive with {@code changeActive}, by this test's updater.
     *
     * @param supplierId the supplier
     */
    private void deactivate(UUID supplierId) {
        moduleDatabase.inTransaction(TenantId.of(businessId), () -> {
            Supplier supplier = supplierRepo.findById(supplierId).orElseThrow();
            supplier.changeActive(false, updatedBy, LATER);
            supplierRepo.flush();
            return supplier;
        });
    }
}
