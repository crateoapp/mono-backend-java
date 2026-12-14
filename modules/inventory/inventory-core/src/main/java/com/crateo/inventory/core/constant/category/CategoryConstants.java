package com.crateo.inventory.core.constant.category;

/**
 * Constants for product categories: the {@code category} table, field names and messages.
 */
public final class CategoryConstants {

    /** Longest category name allowed, the size of {@code category.name}. */
    public static final int MAX_CATEGORY_NAME_LENGTH = 80;

    /* ---------- Table ---------- */
    public static final String TABLE_CATEGORY = "category";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_CATEGORY_ID = "categoryId";

    /* ---------- Messages ---------- */
    /** Detail of the {@code COMMON_NOT_FOUND} error for a category the business does not have. */
    public static final String DETAIL_CATEGORY_NOT_FOUND = "Category %s was not found";
    /** Detail of the {@code COMMON_CONFLICT} error when the category changed since the version the caller saw. */
    public static final String DETAIL_CATEGORY_CHANGED =
            "Category %s changed since version %d; reload it and try again";
    /** Detail of the {@code COMMON_CONFLICT} error for a name another of the business's categories has. */
    public static final String DETAIL_CATEGORY_NAME_TAKEN = "A category named %s already exists";
    /** Detail of the {@code COMMON_VALIDATION_FAILED} error for a product put in a missing or inactive category. */
    public static final String DETAIL_CATEGORY_NOT_ACTIVE = "Category %s does not exist or is inactive";

    /**
     * Not instantiable.
     */
    private CategoryConstants() {
    }
}
