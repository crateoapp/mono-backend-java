package com.crateo.platform.contracts.page;

import static com.crateo.platform.contracts.page.PageConstants.FIELD_ITEMS;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * One page of results from a cursor-paginated query.
 *
 * @param items      the items on this page, in sort order; an immutable copy
 * @param nextCursor the cursor for the next page, or {@code null} when this is the last page
 * @param <T>        the item type
 */
public record CursorPage<T>(@NotNull List<T> items, @Nullable String nextCursor) {

    /**
     * Validates the record and makes {@code items} an immutable copy. O(n) in the number of items.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code items} is null
     * @throws NullPointerException when {@code items} contains a null element
     */
    public CursorPage {
        Guards.requireNonNull(items, FIELD_ITEMS);
        items = List.copyOf(items);
    }

    /**
     * Creates a page that has more results after it.
     *
     * @param items      the items on this page
     * @param nextCursor the cursor for the next page
     * @param <T>        the item type
     * @return the page
     */
    public static <T> CursorPage<T> of(@NotNull List<T> items, @Nullable String nextCursor) {
        return new CursorPage<>(items, nextCursor);
    }

    /**
     * Creates the last page, with no next cursor.
     *
     * @param items the items on this page
     * @param <T>   the item type
     * @return the last page
     */
    public static <T> CursorPage<T> last(@NotNull List<T> items) {
        return new CursorPage<>(items, null);
    }

    /**
     * Creates an empty last page.
     *
     * @param <T> the item type
     * @return an empty page with no next cursor
     */
    public static <T> CursorPage<T> empty() {
        return new CursorPage<>(List.of(), null);
    }

    /**
     * Tells whether another page follows this one.
     *
     * @return {@code true} when {@code nextCursor} is present
     */
    public boolean hasNext() {
        return Objects.nonNull(nextCursor);
    }
}
