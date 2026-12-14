package com.crateo.inventory.core.service.impl.category;

import static com.crateo.inventory.core.constant.category.CategoryConstants.DETAIL_CATEGORY_CHANGED;
import static com.crateo.inventory.core.constant.category.CategoryConstants.DETAIL_CATEGORY_NAME_TAKEN;
import static com.crateo.inventory.core.constant.category.CategoryConstants.DETAIL_CATEGORY_NOT_FOUND;

import com.crateo.inventory.core.config.InventoryTransactional;
import com.crateo.inventory.core.entity.Category;
import com.crateo.inventory.core.model.category.CategoryEdit;
import com.crateo.inventory.core.model.category.CategoryListQuery;
import com.crateo.inventory.core.model.category.CategoryStatusChange;
import com.crateo.inventory.core.model.category.NewCategory;
import com.crateo.inventory.core.model.category.StoredCategory;
import com.crateo.inventory.core.repo.CategoryRepo;
import com.crateo.inventory.core.service.category.CategoryService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.IdRange;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * {@code CategoryService} over {@code CategoryRepo}. Each change reads the category (one query) and flushes it (one
 * statement), so a clash on the unique name or a concurrent change surfaces inside the method as a {@code 409}.
 */
@Service
public class CategoryServiceImpl implements CategoryService {

    private static final Logger log = LoggerFactory.getLogger(CategoryServiceImpl.class);

    private final Clock clock;
    private final CategoryRepo categoryRepo;

    /**
     * Creates the service.
     *
     * @param clock        the clock for creation and change times
     * @param categoryRepo the category store
     */
    public CategoryServiceImpl(Clock clock, CategoryRepo categoryRepo) {
        this.clock = clock;
        this.categoryRepo = categoryRepo;
    }

    @Override
    @InventoryTransactional
    public StoredCategory create(NewCategory newCategory) {
        UUID categoryId = Ids.newId();
        String name = StringUtils.normalizeSpace(newCategory.name());
        Category category = new Category(categoryId, clock.instant(), newCategory.createdBy(),
                newCategory.businessId(), name);
        try {
            categoryRepo.saveAndFlush(category);
        } catch (DataIntegrityViolationException e) {
            throw nameTaken(name, e);
        }
        log.info("Created category {} ({}) for business {} by user {}", categoryId, name, newCategory.businessId(),
                newCategory.createdBy());
        return StoredCategory.from(category);
    }

    @Override
    @InventoryTransactional(readOnly = true)
    public CursorPage<StoredCategory> list(CategoryListQuery query) {
        CursorPageRequest pageRequest = query.pageRequest();
        IdRange range = IdCursors.bounds(pageRequest);
        List<Category> fetched = categoryRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()),
                range.lower(), range.upper(), query.active());
        CursorPage<Category> rows = IdCursors.page(fetched, pageRequest, Category::getId);
        return CursorPage.of(rows.items().stream().map(StoredCategory::from).toList(), rows.nextCursor());
    }

    @Override
    @InventoryTransactional
    public StoredCategory update(CategoryEdit edit) {
        Category category = currentAt(edit.categoryId(), edit.version());
        String name = StringUtils.normalizeSpace(edit.name());
        category.rename(name, edit.updatedBy(), clock.instant());
        try {
            categoryRepo.flush();
        } catch (DataIntegrityViolationException e) {
            throw nameTaken(name, e);
        } catch (OptimisticLockingFailureException e) {
            throw changed(edit.categoryId(), edit.version(), e);
        }
        log.info("Renamed category {} ({}) as version {} by user {}", edit.categoryId(), name, category.getVersion(),
                edit.updatedBy());
        return StoredCategory.from(category);
    }

    @Override
    @InventoryTransactional
    public StoredCategory changeStatus(CategoryStatusChange change) {
        UUID categoryId = change.categoryId();
        Category category = currentAt(categoryId, change.version());
        if (category.isActive() == change.active()) {
            return StoredCategory.from(category);
        }
        category.changeActive(change.active(), change.updatedBy(), clock.instant());
        try {
            categoryRepo.flush();
        } catch (OptimisticLockingFailureException e) {
            throw changed(categoryId, change.version(), e);
        }
        log.info("Set category {} ({}) active={} as version {} by user {}", categoryId, category.getName(),
                change.active(), category.getVersion(), change.updatedBy());
        return StoredCategory.from(category);
    }

    /**
     * Loads category {@code categoryId} of the current tenant and checks it is still at {@code version}.
     *
     * @param categoryId the category
     * @param version    the version the caller read
     * @return the category
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when there is no such category; with
     *                         {@code COMMON_CONFLICT} when it is at another version
     */
    private Category currentAt(UUID categoryId, long version) {
        Category category = categoryRepo.findById(categoryId).orElseThrow(() -> notFound(categoryId));
        if (category.getVersion() != version) {
            throw changed(categoryId, version, null);
        }
        return category;
    }

    /**
     * Builds the {@code COMMON_NOT_FOUND} error for {@code categoryId}.
     *
     * @param categoryId the category
     * @return the error
     */
    private static CrateoException notFound(UUID categoryId) {
        return new CrateoException(CommonErrorCode.NOT_FOUND, String.format(DETAIL_CATEGORY_NOT_FOUND, categoryId));
    }

    /**
     * Builds the {@code COMMON_CONFLICT} error for a category changed since {@code version}.
     *
     * @param categoryId the category
     * @param version    the version the caller read
     * @param cause      the optimistic-lock failure, or {@code null} when the version was compared directly
     * @return the error
     */
    private static CrateoException changed(UUID categoryId, long version, @Nullable Throwable cause) {
        return new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_CATEGORY_CHANGED, categoryId,
                version), cause);
    }

    /**
     * Builds the {@code COMMON_CONFLICT} error for a name another category has.
     *
     * @param name  the name, normalized
     * @param cause the unique-index violation
     * @return the error
     */
    private static CrateoException nameTaken(String name, Throwable cause) {
        return new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_CATEGORY_NAME_TAKEN, name), cause);
    }
}
