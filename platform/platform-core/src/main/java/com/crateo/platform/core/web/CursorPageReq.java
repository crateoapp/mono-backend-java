package com.crateo.platform.core.web;

import static com.crateo.platform.contracts.page.PageConstants.MAX_CURSOR_LENGTH;
import static com.crateo.platform.contracts.page.PageConstants.MAX_PAGE_SIZE;
import static com.crateo.platform.contracts.page.PageConstants.MIN_PAGE_SIZE;

import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Query parameters every cursor-paged list takes, bound with {@code @Valid @ModelAttribute}. A list with filters
 * extends it and adds them. A class rather than a record so lists can share these fields; Spring fills it through the
 * setters, once per request.
 */
public class CursorPageReq {

    @Size(max = MAX_CURSOR_LENGTH)
    private @Nullable String cursor;

    @Min(MIN_PAGE_SIZE)
    @Max(MAX_PAGE_SIZE)
    private @Nullable Integer size;

    private @Nullable SortDirection sortDir;

    /**
     * Returns the page asked for, with {@code DEFAULT_PAGE_SIZE} and {@code DEFAULT_SORT_DIRECTION} for what was
     * omitted.
     *
     * @return the request for {@code cursor}, {@code size} and {@code sortDir}
     */
    public CursorPageRequest pageRequest() {
        return CursorPageRequest.of(cursor, size, sortDir);
    }

    /**
     * Returns the previous page's {@code nextCursor}.
     *
     * @return the {@code cursor}, or {@code null} for the first page
     */
    public @Nullable String getCursor() {
        return cursor;
    }

    /**
     * Sets the previous page's {@code nextCursor}.
     *
     * @param cursor the cursor, or {@code null} for the first page
     */
    public void setCursor(@Nullable String cursor) {
        this.cursor = cursor;
    }

    /**
     * Returns the page size.
     *
     * @return the {@code size}, or {@code null} for {@code DEFAULT_PAGE_SIZE}
     */
    public @Nullable Integer getSize() {
        return size;
    }

    /**
     * Sets the page size.
     *
     * @param size the size, or {@code null} for {@code DEFAULT_PAGE_SIZE}
     */
    public void setSize(@Nullable Integer size) {
        this.size = size;
    }

    /**
     * Returns the order to read in.
     *
     * @return the {@code sortDir}, or {@code null} for {@code DEFAULT_SORT_DIRECTION}
     */
    public @Nullable SortDirection getSortDir() {
        return sortDir;
    }

    /**
     * Sets the order to read in.
     *
     * @param sortDir the direction, or {@code null} for {@code DEFAULT_SORT_DIRECTION}
     */
    public void setSortDir(@Nullable SortDirection sortDir) {
        this.sortDir = sortDir;
    }
}
