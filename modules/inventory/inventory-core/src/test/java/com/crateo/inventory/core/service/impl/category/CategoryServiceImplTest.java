package com.crateo.inventory.core.service.impl.category;

import static com.crateo.inventory.core.InventoryTestFixtures.CATEGORY_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.CLOCK;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.category;
import static com.crateo.inventory.core.constant.category.CategoryConstants.DETAIL_CATEGORY_CHANGED;
import static com.crateo.inventory.core.constant.category.CategoryConstants.DETAIL_CATEGORY_NAME_TAKEN;
import static com.crateo.inventory.core.constant.category.CategoryConstants.DETAIL_CATEGORY_NOT_FOUND;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.inventory.core.entity.Category;
import com.crateo.inventory.core.model.category.CategoryEdit;
import com.crateo.inventory.core.model.category.CategoryListQuery;
import com.crateo.inventory.core.model.category.CategoryStatusChange;
import com.crateo.inventory.core.model.category.NewCategory;
import com.crateo.inventory.core.model.category.StoredCategory;
import com.crateo.inventory.core.repo.CategoryRepo;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.IdRange;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Limit;

/**
 * Unit tests for {@code CategoryServiceImpl}: creating, listing, renaming and (de)activating categories, with their
 * {@code NOT_FOUND} and {@code CONFLICT} cases.
 */
class CategoryServiceImplTest {

    private static final int PAGE_SIZE = 1;
    private static final long STALE_VERSION = VERSION + 1;
    private static final String UNNORMALIZED_NAME = "  Soft \t drinks ";
    private static final String OLD_NAME = "Drinks";
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID USER_ID = Ids.newId();
    private static final UUID CATEGORY_ID = Ids.newId();

    private final CategoryRepo categoryRepo = mock(CategoryRepo.class);
    private final CategoryServiceImpl categoryServiceImpl = new CategoryServiceImpl(CLOCK, categoryRepo);

    /**
     * Verifies {@code create} saves and flushes an active category with the name's spaces collapsed, for the
     * business and by the user, and returns it.
     */
    @Test
    void createSavesTheNormalizedName() {
        StoredCategory created = categoryServiceImpl.create(new NewCategory(BUSINESS_ID, USER_ID, UNNORMALIZED_NAME));

        ArgumentCaptor<Category> saved = ArgumentCaptor.forClass(Category.class);
        verify(categoryRepo).saveAndFlush(saved.capture());
        Category category = saved.getValue();
        assertThat(category.getName()).isEqualTo(CATEGORY_NAME);
        assertThat(category.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(category.getCreatedBy()).isEqualTo(USER_ID);
        assertThat(category.getCreatedAt()).isEqualTo(NOW);
        assertThat(created).isEqualTo(StoredCategory.from(category));
    }

    /**
     * Verifies {@code create} turns a unique-index clash into {@code CONFLICT} naming the normalized name, keeping the
     * cause.
     */
    @Test
    void createRefusesATakenName() {
        DataIntegrityViolationException clash = new DataIntegrityViolationException(CATEGORY_NAME);
        when(categoryRepo.saveAndFlush(any(Category.class))).thenThrow(clash);

        Throwable thrown = catchThrowable(() -> categoryServiceImpl.create(new NewCategory(BUSINESS_ID, USER_ID,
                UNNORMALIZED_NAME)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_CATEGORY_NAME_TAKEN, CATEGORY_NAME));
        assertThat(thrown).hasCause(clash);
    }

    /**
     * Verifies {@code list} asks for one row more than the page with the filter, and returns a full page with a next
     * cursor.
     */
    @Test
    void listReturnsAPageWithTheFilter() {
        CursorPageRequest pageRequest = CursorPageRequest.first(PAGE_SIZE);
        IdRange range = IdCursors.bounds(pageRequest);
        List<Category> fetched = List.of(category(BUSINESS_ID), category(BUSINESS_ID));
        when(categoryRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()), range.lower(),
                range.upper(), true)).thenReturn(fetched);

        CursorPage<StoredCategory> page = categoryServiceImpl.list(new CategoryListQuery(true, pageRequest));

        assertThat(page.items()).containsExactly(StoredCategory.from(fetched.getFirst()));
        assertThat(page.nextCursor()).isEqualTo(IdCursors.page(fetched, pageRequest, Category::getId).nextCursor());
    }

    /**
     * Verifies {@code list} without a filter passes {@code null} and returns the last page empty.
     */
    @Test
    void listWithoutFilter() {
        CursorPageRequest pageRequest = CursorPageRequest.first();
        IdRange range = IdCursors.bounds(pageRequest);
        when(categoryRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()), range.lower(),
                range.upper(), null)).thenReturn(List.of());

        CursorPage<StoredCategory> page = categoryServiceImpl.list(new CategoryListQuery(null, pageRequest));

        assertThat(page.items()).isEmpty();
        assertThat(page.nextCursor()).isNull();
    }

    /**
     * Verifies {@code update} renames the category at the asked version with the name normalized, flushes, and
     * returns it naming the user.
     */
    @Test
    void updateRenames() {
        stubCategory();

        StoredCategory saved = categoryServiceImpl.update(edit(VERSION));

        verify(categoryRepo).flush();
        assertThat(saved.name()).isEqualTo(CATEGORY_NAME);
        assertThat(saved.updatedBy()).isEqualTo(USER_ID);
        assertThat(saved.updatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies {@code update} of a category missing from the business is {@code NOT_FOUND}.
     */
    @Test
    void updateOfMissingCategoryIsNotFound() {
        when(categoryRepo.findById(CATEGORY_ID)).thenReturn(Optional.empty());

        Throwable thrown = catchThrowable(() -> categoryServiceImpl.update(edit(VERSION)));

        assertFailure(thrown, CommonErrorCode.NOT_FOUND, String.format(DETAIL_CATEGORY_NOT_FOUND, CATEGORY_ID));
    }

    /**
     * Verifies {@code update} at a version other than the stored one is {@code CONFLICT} and flushes nothing.
     */
    @Test
    void updateAtStaleVersionConflicts() {
        Category category = stubCategory();

        Throwable thrown = catchThrowable(() -> categoryServiceImpl.update(edit(STALE_VERSION)));

        assertFailure(thrown, CommonErrorCode.CONFLICT,
                String.format(DETAIL_CATEGORY_CHANGED, CATEGORY_ID, STALE_VERSION));
        verify(categoryRepo, never()).flush();
        assertThat(category.getName()).isEqualTo(OLD_NAME);
    }

    /**
     * Verifies {@code update} turns a unique-index clash on flush into {@code CONFLICT} naming the normalized name.
     */
    @Test
    void updateRefusesATakenName() {
        stubCategory();
        DataIntegrityViolationException clash = new DataIntegrityViolationException(CATEGORY_NAME);
        doThrow(clash).when(categoryRepo).flush();

        Throwable thrown = catchThrowable(() -> categoryServiceImpl.update(edit(VERSION)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_CATEGORY_NAME_TAKEN, CATEGORY_NAME));
        assertThat(thrown).hasCause(clash);
    }

    /**
     * Verifies {@code update} turns a concurrent change caught on flush into {@code CONFLICT}, keeping the cause.
     */
    @Test
    void updateLosingARaceConflicts() {
        stubCategory();
        OptimisticLockingFailureException race = new OptimisticLockingFailureException(CATEGORY_NAME);
        doThrow(race).when(categoryRepo).flush();

        Throwable thrown = catchThrowable(() -> categoryServiceImpl.update(edit(VERSION)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_CATEGORY_CHANGED, CATEGORY_ID, VERSION));
        assertThat(thrown).hasCause(race);
    }

    /**
     * Verifies {@code changeStatus} deactivates the category, flushes, and returns it naming the user.
     */
    @Test
    void changeStatusDeactivates() {
        stubCategory();

        StoredCategory saved = categoryServiceImpl.changeStatus(statusChange(false));

        verify(categoryRepo).flush();
        assertThat(saved.active()).isFalse();
        assertThat(saved.updatedBy()).isEqualTo(USER_ID);
    }

    /**
     * Verifies {@code changeStatus} to the state the category is already in returns it unchanged without a flush.
     */
    @Test
    void changeStatusToTheSameStateIsANoOp() {
        Category category = stubCategory();

        StoredCategory saved = categoryServiceImpl.changeStatus(statusChange(true));

        verify(categoryRepo, never()).flush();
        assertThat(saved).isEqualTo(StoredCategory.from(category));
        assertThat(saved.updatedBy()).isNull();
    }

    /**
     * Verifies {@code changeStatus} turns a concurrent change caught on flush into {@code CONFLICT}, keeping the
     * cause.
     */
    @Test
    void changeStatusLosingARaceConflicts() {
        stubCategory();
        OptimisticLockingFailureException race = new OptimisticLockingFailureException(CATEGORY_NAME);
        doThrow(race).when(categoryRepo).flush();

        Throwable thrown = catchThrowable(() -> categoryServiceImpl.changeStatus(statusChange(false)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_CATEGORY_CHANGED, CATEGORY_ID, VERSION));
        assertThat(thrown).hasCause(race);
    }

    /**
     * Stubs {@code findById} of {@code CATEGORY_ID} with a new active category named {@code OLD_NAME}.
     *
     * @return the stubbed category
     */
    private Category stubCategory() {
        Category category = new Category(CATEGORY_ID, NOW, Ids.newId(), BUSINESS_ID, OLD_NAME);
        when(categoryRepo.findById(CATEGORY_ID)).thenReturn(Optional.of(category));
        return category;
    }

    /**
     * Builds a rename of {@code CATEGORY_ID} at {@code version} to {@code UNNORMALIZED_NAME}.
     *
     * @param version the version the caller read
     * @return the edit
     */
    private static CategoryEdit edit(long version) {
        return new CategoryEdit(CATEGORY_ID, version, USER_ID, UNNORMALIZED_NAME);
    }

    /**
     * Builds a status change of {@code CATEGORY_ID} at {@code VERSION} to {@code active}.
     *
     * @param active the state asked for
     * @return the change
     */
    private static CategoryStatusChange statusChange(boolean active) {
        return new CategoryStatusChange(CATEGORY_ID, VERSION, USER_ID, active);
    }

    /**
     * Asserts {@code thrown} is a {@code CrateoException} with {@code errorCode} and {@code detail}.
     *
     * @param thrown    what the call threw
     * @param errorCode the expected error code
     * @param detail    the expected message
     */
    private static void assertFailure(Throwable thrown, CommonErrorCode errorCode, String detail) {
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(errorCode);
    }
}
