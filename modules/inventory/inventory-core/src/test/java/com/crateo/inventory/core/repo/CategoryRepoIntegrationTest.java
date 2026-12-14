package com.crateo.inventory.core.repo;

import static com.crateo.inventory.core.InventoryTestFixtures.CATEGORY_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIGHEST_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.LOWEST_ID;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.inventory.core.entity.Category;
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
 * Runs {@code CategoryRepo} against the real inventory schema: the round trip, tenant isolation, the per-business
 * unique name ignoring case and accents, a rename and its version check, {@code existsActive} and {@code findPage}.
 * Starting the database also validates the {@code Category} mapping against changeSet {@code inventory-004}.
 */
@Tag(INTEGRATION)
class CategoryRepoIntegrationTest {

    private static final String NAME_OTHER_CASE = "SOFT DRINKS";
    private static final String ACCENTED_NAME = "Café";
    private static final String UNACCENTED_NAME = "Cafe";
    private static final String SECOND_NAME = "Beverages";
    private static final String THIRD_NAME = "Snacks";
    private static final long NEW_VERSION = 0L;
    private static final long CHANGED_VERSION = 1L;
    private static final int PAGE_SIZE = 10;
    private static final int SMALL_PAGE_SIZE = 2;
    private static final Instant LATER = NOW.plusSeconds(60);

    private final ModuleDatabase moduleDatabase = InventoryDatabase.get();
    private final CategoryRepo categoryRepo = moduleDatabase.repository(CategoryRepo.class);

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
     * Verifies a category saved in its business's scope reads back with every column intact.
     */
    @Test
    void saveInTenantScopeRoundTrips() {
        UUID id = Ids.newId();
        save(businessId, category(id, businessId, CATEGORY_NAME));

        Category found = moduleDatabase.inTransaction(() -> categoryRepo.findById(id)).orElseThrow();

        assertThat(found.getBusinessId()).isEqualTo(businessId);
        assertThat(found.getName()).isEqualTo(CATEGORY_NAME);
        assertThat(found.isActive()).isTrue();
        assertThat(found.getCreatedBy()).isEqualTo(createdBy);
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
        assertThat(found.getUpdatedAt()).isEqualTo(NOW);
        assertThat(found.getUpdatedBy()).isNull();
        assertThat(found.getVersion()).isEqualTo(NEW_VERSION);
    }

    /**
     * Verifies a tenant scope sees only its own business's categories, by ID and in a listing.
     */
    @Test
    void tenantScopeSeesOnlyItsBusiness() {
        UUID id = Ids.newId();
        UUID otherId = Ids.newId();
        save(businessId, category(id, businessId, CATEGORY_NAME));
        save(otherBusinessId, category(otherId, otherBusinessId, CATEGORY_NAME));

        List<Category> all = moduleDatabase.inTransaction(TenantId.of(businessId), categoryRepo::findAll);
        Optional<Category> other = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> categoryRepo.findById(otherId));

        assertThat(all).extracting(Category::getId).containsExactly(id);
        assertThat(other).isEmpty();
    }

    /**
     * Verifies a save in one business's scope can't create a category for another business.
     */
    @Test
    void saveInTenantScopeRefusesAnotherBusiness() {
        UUID id = Ids.newId();

        Throwable thrown = catchThrowable(() -> save(businessId, category(id, otherBusinessId, CATEGORY_NAME)));

        assertThat(thrown).satisfiesAnyOf(
                e -> assertThat(e).isInstanceOf(PropertyValueException.class),
                e -> assertThat(e).hasRootCauseInstanceOf(PropertyValueException.class));
        assertThat(moduleDatabase.inTransaction(() -> categoryRepo.findById(id))).isEmpty();
    }

    /**
     * Verifies a business can't have two categories whose names differ only in case or accents, while another
     * business may use the same name.
     *
     * @param first  the name saved first
     * @param second the name refused
     */
    @ParameterizedTest
    @MethodSource("equalNames")
    void nameIsUniquePerBusinessIgnoringCaseAndAccents(String first, String second) {
        save(businessId, category(Ids.newId(), businessId, first));
        save(otherBusinessId, category(Ids.newId(), otherBusinessId, second));

        Throwable thrown = catchThrowable(() -> save(businessId, category(Ids.newId(), businessId, second)));

        assertThat(thrown).hasRootCauseInstanceOf(SQLIntegrityConstraintViolationException.class);
    }

    /**
     * Verifies a rename is stored with the user and time and moves the version on, and a change made on a copy read
     * before it is refused by the version check.
     */
    @Test
    void renameIsVersioned() {
        UUID id = Ids.newId();
        save(businessId, category(id, businessId, CATEGORY_NAME));
        Category stale = moduleDatabase.inTransaction(() -> categoryRepo.findById(id)).orElseThrow();

        moduleDatabase.inTransaction(TenantId.of(businessId), () -> {
            Category category = categoryRepo.findById(id).orElseThrow();
            category.rename(SECOND_NAME, updatedBy, LATER);
            categoryRepo.flush();
            return category;
        });
        Category renamed = moduleDatabase.inTransaction(() -> categoryRepo.findById(id)).orElseThrow();
        stale.rename(THIRD_NAME, updatedBy, LATER);
        Throwable thrown = catchThrowable(() -> save(businessId, stale));

        assertThat(renamed.getName()).isEqualTo(SECOND_NAME);
        assertThat(renamed.getUpdatedBy()).isEqualTo(updatedBy);
        assertThat(renamed.getUpdatedAt()).isEqualTo(LATER);
        assertThat(renamed.getVersion()).isEqualTo(CHANGED_VERSION);
        assertThat(Stream.iterate(thrown, Objects::nonNull, Throwable::getCause))
                .anyMatch(e -> e instanceof OptimisticLockException || e instanceof StaleObjectStateException);
    }

    /**
     * Verifies {@code existsActive} in a business's scope is true only for its own active category, not an inactive
     * one, another business's, or an unknown ID.
     */
    @Test
    void existsActiveFindsOnlyThisBusinessActiveCategory() {
        UUID activeId = Ids.newId();
        UUID inactiveId = Ids.newId();
        UUID otherId = Ids.newId();
        save(businessId, category(activeId, businessId, CATEGORY_NAME));
        save(businessId, category(inactiveId, businessId, SECOND_NAME));
        save(otherBusinessId, category(otherId, otherBusinessId, CATEGORY_NAME));
        deactivate(inactiveId);

        List<Boolean> found = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> Stream.of(activeId, inactiveId, otherId, Ids.newId()).map(categoryRepo::existsActive).toList());

        assertThat(found).containsExactly(true, false, false, false);
    }

    /**
     * Verifies {@code findPage} returns only this business's categories in ID order either way, keeps inside the
     * bounds and limit, and filters by state.
     */
    @Test
    void findPageSortsBoundsAndFilters() {
        List<UUID> ids = List.of(Ids.newId(), Ids.newId(), Ids.newId());
        save(businessId, category(ids.getFirst(), businessId, CATEGORY_NAME));
        save(businessId, category(ids.get(1), businessId, SECOND_NAME));
        save(businessId, category(ids.getLast(), businessId, THIRD_NAME));
        save(otherBusinessId, category(Ids.newId(), otherBusinessId, CATEGORY_NAME));
        deactivate(ids.get(1));

        assertThat(findPage(SortDirection.ASC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, null)).containsExactlyElementsOf(ids);
        assertThat(findPage(SortDirection.DESC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, null))
                .containsExactlyElementsOf(ids.reversed());
        assertThat(findPage(SortDirection.ASC, PAGE_SIZE, ids.getFirst(), ids.getLast(), null))
                .containsExactly(ids.get(1));
        assertThat(findPage(SortDirection.ASC, SMALL_PAGE_SIZE, LOWEST_ID, HIGHEST_ID, null))
                .containsExactlyElementsOf(ids.subList(0, SMALL_PAGE_SIZE));
        assertThat(findPage(SortDirection.ASC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, false)).containsExactly(ids.get(1));
        assertThat(findPage(SortDirection.ASC, PAGE_SIZE, LOWEST_ID, HIGHEST_ID, true))
                .containsExactly(ids.getFirst(), ids.getLast());
    }

    /**
     * Names that differ only in case or accents, which the table's collation treats as equal.
     *
     * @return pairs of a saved name and a clashing one
     */
    static Stream<Arguments> equalNames() {
        return Stream.of(
                Arguments.of(CATEGORY_NAME, NAME_OTHER_CASE),
                Arguments.of(ACCENTED_NAME, UNACCENTED_NAME));
    }

    /**
     * Runs {@code findPage} in this business's scope.
     *
     * @param direction the sort direction
     * @param size      the most rows to return
     * @param lower     the exclusive lower ID bound
     * @param upper     the exclusive upper ID bound
     * @param active    the state to keep, or {@code null} for both
     * @return the IDs found, in order
     */
    private List<UUID> findPage(SortDirection direction, int size, UUID lower, UUID upper, @Nullable Boolean active) {
        CursorPageRequest pageRequest = new CursorPageRequest(null, size, direction);
        List<Category> found = moduleDatabase.inTransaction(TenantId.of(businessId), () -> categoryRepo.findPage(
                IdCursors.sort(pageRequest), Limit.of(size), lower, upper, active));
        return found.stream().map(Category::getId).toList();
    }

    /**
     * Builds a category of {@code business} named {@code name}, created by this test's user at {@code NOW}.
     *
     * @param id       the category's ID
     * @param business the business it belongs to
     * @param name     the name
     * @return the category
     */
    private Category category(UUID id, UUID business, String name) {
        return new Category(id, NOW, createdBy, business, name);
    }

    /**
     * Saves {@code category} in {@code scope}'s tenant scope and flushes, so constraint failures surface here.
     *
     * @param scope    the business whose scope the save runs in
     * @param category the category
     * @return the saved category
     */
    private Category save(UUID scope, Category category) {
        return moduleDatabase.inTransaction(TenantId.of(scope), () -> categoryRepo.saveAndFlush(category));
    }

    /**
     * Marks category {@code categoryId} of this business inactive, by this test's updater.
     *
     * @param categoryId the category
     */
    private void deactivate(UUID categoryId) {
        moduleDatabase.inTransaction(TenantId.of(businessId), () -> {
            Category category = categoryRepo.findById(categoryId).orElseThrow();
            category.changeActive(false, updatedBy, LATER);
            categoryRepo.flush();
            return category;
        });
    }
}
