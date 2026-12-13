package com.crateo.platform.contracts.page;

/**
 * Constants for cursor pagination: page size limits, the cursor length limit, the default direction and the page
 * field names.
 */
public final class PageConstants {

    public static final int MIN_PAGE_SIZE = 1;
    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 100;
    public static final int MAX_CURSOR_LENGTH = 512;
    /** Lists are read newest first unless the client asks otherwise. */
    public static final SortDirection DEFAULT_SORT_DIRECTION = SortDirection.DESC;

    /* ---------- Field names used in validation messages ---------- */

    public static final String FIELD_CURSOR = "cursor";
    public static final String FIELD_SIZE = "size";
    public static final String FIELD_DIRECTION = "direction";
    public static final String FIELD_ITEMS = "items";

    /**
     * Prevents instantiation of this constants' holder.
     */
    private PageConstants() {
    }
}
