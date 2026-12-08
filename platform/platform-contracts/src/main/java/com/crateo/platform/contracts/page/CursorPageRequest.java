package com.crateo.platform.contracts.page;

import static com.crateo.platform.contracts.page.PageConstants.DEFAULT_PAGE_SIZE;
import static com.crateo.platform.contracts.page.PageConstants.FIELD_CURSOR;
import static com.crateo.platform.contracts.page.PageConstants.FIELD_SIZE;
import static com.crateo.platform.contracts.page.PageConstants.MAX_CURSOR_LENGTH;
import static com.crateo.platform.contracts.page.PageConstants.MAX_PAGE_SIZE;
import static com.crateo.platform.contracts.page.PageConstants.MIN_PAGE_SIZE;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;

/**
 * A request for one page of a cursor-paginated query. The cursor is opaque to callers: it encodes the
 * last-seen sort key (e.g. {@code (created_at, id)}), never a row offset. The owning module encodes
 * and decodes it.
 *
 * @param cursor the cursor from the previous page's {@code nextCursor}, or {@code null} for the first page
 * @param size   the page size, between {@code MIN_PAGE_SIZE} and {@code MAX_PAGE_SIZE}
 */
public record CursorPageRequest(
        @Nullable @Size(max = MAX_CURSOR_LENGTH)
        String cursor,

        @Min(MIN_PAGE_SIZE) @Max(MAX_PAGE_SIZE)
        int size
) {

    /**
     * Validates the record. A blank {@code cursor} (e.g. an empty {@code ?cursor=} query parameter) is
     * treated as the first page and stored as {@code null}.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code size} is out of range or
     *                         {@code cursor} is longer than {@code MAX_CURSOR_LENGTH}
     */
    public CursorPageRequest {
        Guards.requireBetween(size, MIN_PAGE_SIZE, MAX_PAGE_SIZE, FIELD_SIZE);
        if (StringUtils.isBlank(cursor)) {
            cursor = null;
        }
        if (Objects.nonNull(cursor)) {
            Guards.requireMaxLength(cursor, MAX_CURSOR_LENGTH, FIELD_CURSOR);
        }
    }

    /**
     * Requests the first page with the default size.
     *
     * @return a first-page request of {@code DEFAULT_PAGE_SIZE}
     */
    public static CursorPageRequest first() {
        return new CursorPageRequest(null, DEFAULT_PAGE_SIZE);
    }

    /**
     * Requests the first page with {@code size} items.
     *
     * @param size the page size
     * @return a first-page request
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code size} is out of range
     */
    public static CursorPageRequest first(@Min(MIN_PAGE_SIZE) @Max(MAX_PAGE_SIZE) int size) {
        return new CursorPageRequest(null, size);
    }

    /**
     * Requests the page after {@code cursor}.
     *
     * @param cursor the previous page's {@code nextCursor}
     * @param size   the page size
     * @return the next-page request
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code size} is out of range or
     *                         {@code cursor} is too long
     */
    public static CursorPageRequest after(
            @Nullable @Size(max = MAX_CURSOR_LENGTH) String cursor,
            @Min(MIN_PAGE_SIZE) @Max(MAX_PAGE_SIZE) int size) {
        return new CursorPageRequest(cursor, size);
    }

    /**
     * Tells whether this request is for the first page.
     *
     * @return {@code true} when there is no {@code cursor}
     */
    public boolean isFirstPage() {
        return Objects.isNull(cursor);
    }
}
