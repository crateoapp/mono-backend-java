package com.crateo.platform.contracts.response;

import static com.crateo.platform.contracts.CrateoAssertions.assertValidationFailure;
import static com.crateo.platform.contracts.response.ResponseConstants.MSG_PAGE_MISMATCH;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code PageMeta}: {@code after} for a following page, the last page and a blank cursor, and the
 * check that {@code hasMore} matches {@code nextCursor}.
 */
class PageMetaTest {

    private static final String NEXT_CURSOR = "eyJpZCI6IjAxOTAifQ";
    private static final String BLANK_CURSOR = "  ";

    /**
     * Verifies {@code after} keeps a non-blank cursor and reports more pages.
     */
    @Test
    void afterCursorHasMore() {
        PageMeta page = PageMeta.after(NEXT_CURSOR);

        assertThat(page.nextCursor()).isEqualTo(NEXT_CURSOR);
        assertThat(page.hasMore()).isTrue();
    }

    /**
     * Verifies {@code after(null)} is the last page.
     */
    @Test
    void afterNullIsLastPage() {
        PageMeta page = PageMeta.after(null);

        assertThat(page.nextCursor()).isNull();
        assertThat(page.hasMore()).isFalse();
    }

    /**
     * Verifies a blank cursor is reported as {@code null} on the last page.
     */
    @Test
    void afterBlankCursorIsLastPage() {
        PageMeta page = PageMeta.after(BLANK_CURSOR);

        assertThat(page.nextCursor()).isNull();
        assertThat(page.hasMore()).isFalse();
    }

    /**
     * Verifies {@code hasMore} without a cursor is rejected with {@code MSG_PAGE_MISMATCH}.
     */
    @Test
    void rejectsHasMoreWithoutCursor() {
        assertValidationFailure(() -> new PageMeta(null, true), MSG_PAGE_MISMATCH);
    }

    /**
     * Verifies a cursor on a page without more is rejected with {@code MSG_PAGE_MISMATCH}.
     */
    @Test
    void rejectsCursorWithoutHasMore() {
        assertValidationFailure(() -> new PageMeta(NEXT_CURSOR, false), MSG_PAGE_MISMATCH);
    }
}
