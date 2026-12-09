package com.crateo.platform.contracts.response;

import static com.crateo.platform.contracts.response.ResponseConstants.MSG_PAGE_MISMATCH;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;

/**
 * Where a cursor-paged list goes next, the {@code page} of an {@code ApiPage}. To get the next page, a client sends
 * {@code nextCursor} back as the {@code cursor} query parameter; {@code hasMore} saves it a null check.
 *
 * @param nextCursor the cursor for the next page, or {@code null} on the last page
 * @param hasMore    whether another page follows; always {@code true} exactly when {@code nextCursor} is not blank
 */
public record PageMeta(@Nullable String nextCursor, boolean hasMore) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code hasMore} does not match whether
     *                         {@code nextCursor} is not blank
     */
    public PageMeta {
        if (hasMore != StringUtils.isNotBlank(nextCursor)) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED, MSG_PAGE_MISMATCH);
        }
    }

    /**
     * Returns the paging for a page followed by {@code nextCursor}, or for the last page when it is {@code null} or
     * blank; a blank cursor is reported as {@code null}. A non-blank cursor is kept as it is, being opaque.
     *
     * @param nextCursor the cursor for the next page, if any
     * @return the paging
     */
    public static PageMeta after(@Nullable String nextCursor) {
        boolean hasMore = StringUtils.isNotBlank(nextCursor);
        return new PageMeta(hasMore ? nextCursor : null, hasMore);
    }
}
