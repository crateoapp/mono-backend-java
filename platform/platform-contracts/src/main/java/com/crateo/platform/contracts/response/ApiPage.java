package com.crateo.platform.contracts.response;

import static com.crateo.platform.contracts.response.ResponseConstants.FIELD_DATA;
import static com.crateo.platform.contracts.response.ResponseConstants.FIELD_MAPPER;
import static com.crateo.platform.contracts.response.ResponseConstants.FIELD_PAGE;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.page.CursorPage;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.function.Function;

/**
 * The success body of every API route that returns a cursor-paged list:
 * {@code {"data": [...], "page": {"nextCursor": ..., "hasMore": ...}}}. Built from the {@code CursorPage} a module's
 * query returns, so ports keep their own paging type. See {@code ApiResult} for the rules every success body follows.
 *
 * @param data the items on this page, in sort order; kept as given, not copied, since the body is built only to be
 *             returned to the client
 * @param page where the list goes next
 * @param <T>  the item type
 */
public record ApiPage<T>(@NotNull List<T> data, @NotNull @Valid PageMeta page) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code data} or {@code page} is null
     */
    public ApiPage {
        Guards.requireNonNull(data, FIELD_DATA);
        Guards.requireNonNull(page, FIELD_PAGE);
    }

    /**
     * Wraps {@code page} as it is, for a query whose items are already the response items.
     *
     * @param page the page from the query
     * @param <T>  the item type
     * @return the body
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code page} is null
     */
    public static <T> ApiPage<T> of(@NotNull CursorPage<T> page) {
        Guards.requireNonNull(page, FIELD_PAGE);
        return new ApiPage<>(page.items(), PageMeta.after(page.nextCursor()));
    }

    /**
     * Wraps {@code page}, turning each item into its response item with {@code mapper}. O(n) in the number of items.
     *
     * @param page   the page from the query
     * @param mapper turns one item into its response item; must not return {@code null}
     * @param <S>    the query's item type
     * @param <T>    the response item type
     * @return the body
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code page} or {@code mapper} is null
     */
    public static <S, T> ApiPage<T> of(@NotNull CursorPage<S> page,
                                       @NotNull Function<? super S, ? extends T> mapper) {
        Guards.requireNonNull(page, FIELD_PAGE);
        Guards.requireNonNull(mapper, FIELD_MAPPER);
        List<T> items = page.items().stream().<T>map(mapper).toList();
        return new ApiPage<>(items, PageMeta.after(page.nextCursor()));
    }
}
