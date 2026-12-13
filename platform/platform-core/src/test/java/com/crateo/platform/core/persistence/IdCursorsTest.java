package com.crateo.platform.core.persistence;

import static com.crateo.platform.contracts.Constants.MSG_INVALID_FORMAT;
import static com.crateo.platform.contracts.page.PageConstants.FIELD_CURSOR;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIGHEST_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.ID_ATTRIBUTE;
import static com.crateo.platform.core.persistence.PersistenceConstants.LOWEST_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.UUID_BYTES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.Sort;

/**
 * Tests {@code IdCursors}: the first page's bounds, the bounds a cursor gives in each direction, trimming the extra
 * row into a cursor, refusing a cursor that is malformed or was read in the other direction, and the sort.
 */
class IdCursorsTest {

    private static final int PAGE_SIZE = 2;
    private static final int CURSOR_LENGTH = 23;
    private static final String NOT_BASE64 = "not*base64";

    private final UUID first = Ids.newId();
    private final UUID second = Ids.newId();
    private final UUID third = Ids.newId();

    /**
     * Verifies the first page, in either direction, may hold every ID.
     *
     * @param direction the direction
     */
    @ParameterizedTest
    @EnumSource(SortDirection.class)
    void firstPageCoversEveryId(SortDirection direction) {
        IdRange range = IdCursors.bounds(new CursorPageRequest(null, PAGE_SIZE, direction));

        assertThat(range).isEqualTo(new IdRange(LOWEST_ID, HIGHEST_ID));
    }

    /**
     * Verifies an ascending page trims the extra row and its cursor continues above the page's last ID.
     */
    @Test
    void ascendingCursorContinuesAboveLastId() {
        CursorPage<UUID> page = IdCursors.page(List.of(first, second, third), request(null, SortDirection.ASC),
                Function.identity());

        assertThat(page.items()).containsExactly(first, second);
        assertThat(page.nextCursor()).hasSize(CURSOR_LENGTH);
        assertThat(IdCursors.bounds(request(page.nextCursor(), SortDirection.ASC)))
                .isEqualTo(new IdRange(second, HIGHEST_ID));
    }

    /**
     * Verifies a descending page's cursor continues below the page's last ID.
     */
    @Test
    void descendingCursorContinuesBelowLastId() {
        CursorPage<UUID> page = IdCursors.page(List.of(third, second, first), request(null, SortDirection.DESC),
                Function.identity());

        assertThat(page.items()).containsExactly(third, second);
        assertThat(IdCursors.bounds(request(page.nextCursor(), SortDirection.DESC)))
                .isEqualTo(new IdRange(LOWEST_ID, second));
    }

    /**
     * Verifies a query that returned no more than the page size gives the last page, with no cursor.
     *
     * @param fetched how many rows the query returned
     */
    @ParameterizedTest
    @ValueSource(ints = {0, 1, PAGE_SIZE})
    void pageWithoutExtraRowIsLast(int fetched) {
        List<UUID> rows = List.of(first, second).subList(0, fetched);

        CursorPage<UUID> page = IdCursors.page(rows, request(null, SortDirection.DESC), Function.identity());

        assertThat(page.items()).containsExactlyElementsOf(rows);
        assertThat(page.hasNext()).isFalse();
    }

    /**
     * Verifies a cursor read in one direction is refused in the other, so a list never continues from the wrong
     * side.
     *
     * @param direction the direction the cursor was read in
     */
    @ParameterizedTest
    @EnumSource(SortDirection.class)
    void refusesCursorFromOtherDirection(SortDirection direction) {
        SortDirection other = direction == SortDirection.ASC ? SortDirection.DESC : SortDirection.ASC;
        String cursor = IdCursors.page(List.of(first, second, third), request(null, direction), Function.identity())
                .nextCursor();

        expectInvalidCursor(() -> IdCursors.bounds(request(cursor, other)));
    }

    /**
     * Verifies a cursor that is not base64url is refused, keeping the decoding failure as the cause.
     */
    @Test
    void refusesNonBase64Cursor() {
        CursorPageRequest request = request(NOT_BASE64, SortDirection.DESC);
        assertThatThrownBy(() -> IdCursors.bounds(request))
                .isInstanceOf(CrateoException.class)
                .hasMessage(String.format(MSG_INVALID_FORMAT, FIELD_CURSOR))
                .hasCauseInstanceOf(IllegalArgumentException.class);
    }

    /**
     * Verifies a cursor holding only an ID, without its direction byte, is refused.
     */
    @Test
    void refusesCursorWithoutDirection() {
        String bare = Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[UUID_BYTES]);

        expectInvalidCursor(() -> IdCursors.bounds(request(bare, SortDirection.DESC)));
    }

    /**
     * Verifies the sort is by ID in the request's direction.
     *
     * @param direction the direction
     */
    @ParameterizedTest
    @EnumSource(SortDirection.class)
    void sortsByIdInDirection(SortDirection direction) {
        Sort sort = IdCursors.sort(request(null, direction));

        assertThat(sort).isEqualTo(Sort.by(Sort.Direction.valueOf(direction.name()), ID_ATTRIBUTE));
    }

    /**
     * Verifies every method refuses a missing argument with {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    void refusesMissingArguments() {
        CursorPageRequest pageRequest = request(null, SortDirection.DESC);
        List<UUID> rows = List.of(first);

        expectValidationFailure(() -> IdCursors.bounds(null));
        expectValidationFailure(() -> IdCursors.sort(null));
        expectValidationFailure(() -> IdCursors.page(null, pageRequest, Function.identity()));
        expectValidationFailure(() -> IdCursors.page(rows, null, Function.identity()));
        expectValidationFailure(() -> IdCursors.page(rows, pageRequest, null));
    }

    /**
     * Builds a request for a page of {@code PAGE_SIZE}.
     *
     * @param cursor    the cursor, or {@code null} for the first page
     * @param direction the direction
     * @return the request
     */
    private static CursorPageRequest request(String cursor, SortDirection direction) {
        return new CursorPageRequest(cursor, PAGE_SIZE, direction);
    }

    /**
     * Asserts {@code call} refuses the cursor with {@code MSG_INVALID_FORMAT}.
     *
     * @param call the call with a bad cursor
     */
    private static void expectInvalidCursor(ThrowingCallable call) {
        expectValidationFailure(call);
        assertThatThrownBy(call).hasMessage(String.format(MSG_INVALID_FORMAT, FIELD_CURSOR));
    }

    /**
     * Asserts {@code call} fails with {@code COMMON_VALIDATION_FAILED}.
     *
     * @param call the call with an invalid argument
     */
    private static void expectValidationFailure(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(CrateoException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED));
    }
}
