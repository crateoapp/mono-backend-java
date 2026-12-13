package com.crateo.platform.contracts.page;

import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.CrateoAssertions.assertValidationFailure;
import static com.crateo.platform.contracts.page.PageConstants.DEFAULT_PAGE_SIZE;
import static com.crateo.platform.contracts.page.PageConstants.DEFAULT_SORT_DIRECTION;
import static com.crateo.platform.contracts.page.PageConstants.FIELD_CURSOR;
import static com.crateo.platform.contracts.page.PageConstants.FIELD_DIRECTION;
import static com.crateo.platform.contracts.page.PageConstants.FIELD_SIZE;
import static com.crateo.platform.contracts.page.PageConstants.MAX_CURSOR_LENGTH;
import static com.crateo.platform.contracts.page.PageConstants.MAX_PAGE_SIZE;
import static com.crateo.platform.contracts.page.PageConstants.MIN_PAGE_SIZE;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code CursorPageRequest}: the server-side page-size bounds, the cursor length limit, the default
 * size and direction, and blank cursors meaning the first page.
 */
class CursorPageRequestTest {

    private static final String CURSOR = "eyJpZCI6IjAxOTAifQ";
    private static final String CURSOR_CHARACTER = "x";

    /**
     * Verifies {@code first()} asks for the first page with {@code DEFAULT_PAGE_SIZE}.
     */
    @Test
    void firstUsesDefaultSize() {
        CursorPageRequest request = CursorPageRequest.first();

        assertThat(request.size()).isEqualTo(DEFAULT_PAGE_SIZE);
        assertThat(request.direction()).isEqualTo(DEFAULT_SORT_DIRECTION);
        assertThat(request.cursor()).isNull();
        assertThat(request.isFirstPage()).isTrue();
    }

    /**
     * Verifies {@code of} fills an omitted size and direction with {@code DEFAULT_PAGE_SIZE} and
     * {@code DEFAULT_SORT_DIRECTION}, newest first.
     */
    @Test
    void ofFillsOmittedValues() {
        CursorPageRequest request = CursorPageRequest.of(null, null, null);

        assertThat(request.size()).isEqualTo(DEFAULT_PAGE_SIZE);
        assertThat(request.direction()).isEqualTo(DEFAULT_SORT_DIRECTION).isEqualTo(SortDirection.DESC);
        assertThat(request.isFirstPage()).isTrue();
    }

    /**
     * Verifies {@code of} keeps the cursor, size and direction a client sent.
     */
    @Test
    void ofKeepsGivenValues() {
        CursorPageRequest request = CursorPageRequest.of(CURSOR, MAX_PAGE_SIZE, SortDirection.ASC);

        assertThat(request).isEqualTo(new CursorPageRequest(CURSOR, MAX_PAGE_SIZE, SortDirection.ASC));
    }

    /**
     * Verifies a request with no direction is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    void rejectsMissingDirection() {
        assertValidationFailure(() -> new CursorPageRequest(CURSOR, DEFAULT_PAGE_SIZE, null),
                String.format(MSG_REQUIRED, FIELD_DIRECTION));
    }

    /**
     * Verifies a query fetches one row more than the page holds.
     */
    @Test
    void fetchSizeIsOneMoreThanSize() {
        assertThat(CursorPageRequest.first(MIN_PAGE_SIZE).fetchSize()).isEqualTo(MIN_PAGE_SIZE + 1);
    }

    /**
     * Verifies {@code after} keeps the cursor and is not the first page.
     */
    @Test
    void afterKeepsCursor() {
        CursorPageRequest request = CursorPageRequest.after(CURSOR, DEFAULT_PAGE_SIZE);

        assertThat(request.cursor()).isEqualTo(CURSOR);
        assertThat(request.isFirstPage()).isFalse();
    }

    /**
     * Verifies both inclusive size bounds are accepted.
     *
     * @param size {@code MIN_PAGE_SIZE} or {@code MAX_PAGE_SIZE}
     */
    @ParameterizedTest
    @ValueSource(ints = {MIN_PAGE_SIZE, MAX_PAGE_SIZE})
    void acceptsSizeBounds(int size) {
        assertThat(CursorPageRequest.first(size).size()).isEqualTo(size);
    }

    /**
     * Verifies sizes outside {@code MIN_PAGE_SIZE}..{@code MAX_PAGE_SIZE} are rejected with {@code MSG_BETWEEN}.
     *
     * @param size the out-of-range size
     */
    @ParameterizedTest
    @ValueSource(ints = {MIN_PAGE_SIZE - 1, MAX_PAGE_SIZE + 1, Integer.MAX_VALUE, Integer.MIN_VALUE})
    void rejectsSizeOutOfRange(int size) {
        assertValidationFailure(() -> CursorPageRequest.after(CURSOR, size),
                String.format(MSG_BETWEEN, FIELD_SIZE, MIN_PAGE_SIZE, MAX_PAGE_SIZE, size));
    }

    /**
     * Verifies an empty or whitespace cursor (e.g. {@code ?cursor=}) is stored as {@code null}, the first page.
     *
     * @param cursor the blank cursor
     */
    @ParameterizedTest
    @EmptySource
    @ValueSource(strings = {" ", "\t"})
    void blankCursorMeansFirstPage(String cursor) {
        CursorPageRequest request = CursorPageRequest.after(cursor, DEFAULT_PAGE_SIZE);

        assertThat(request.cursor()).isNull();
        assertThat(request.isFirstPage()).isTrue();
    }

    /**
     * Verifies a cursor exactly {@code MAX_CURSOR_LENGTH} long is accepted.
     */
    @Test
    void acceptsMaximumCursorLength() {
        String cursor = CURSOR_CHARACTER.repeat(MAX_CURSOR_LENGTH);

        assertThat(CursorPageRequest.after(cursor, DEFAULT_PAGE_SIZE).cursor()).isEqualTo(cursor);
    }

    /**
     * Verifies a cursor over {@code MAX_CURSOR_LENGTH} is rejected with {@code MSG_MAX_LENGTH}.
     */
    @Test
    void rejectsOverlongCursor() {
        int length = MAX_CURSOR_LENGTH + 1;
        String cursor = CURSOR_CHARACTER.repeat(length);

        assertValidationFailure(() -> CursorPageRequest.after(cursor, DEFAULT_PAGE_SIZE),
                String.format(MSG_MAX_LENGTH, FIELD_CURSOR, MAX_CURSOR_LENGTH, length));
    }
}
