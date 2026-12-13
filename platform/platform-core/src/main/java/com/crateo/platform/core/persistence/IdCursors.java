package com.crateo.platform.core.persistence;

import static com.crateo.platform.contracts.Constants.MSG_INVALID_FORMAT;
import static com.crateo.platform.contracts.page.PageConstants.FIELD_CURSOR;
import static com.crateo.platform.contracts.page.PageConstants.FIELD_ITEMS;
import static com.crateo.platform.core.persistence.PersistenceConstants.ASC_CURSOR_CODE;
import static com.crateo.platform.core.persistence.PersistenceConstants.DESC_CURSOR_CODE;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID_OF;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIGHEST_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.ID_ATTRIBUTE;
import static com.crateo.platform.core.persistence.PersistenceConstants.ID_CURSOR_BYTES;
import static com.crateo.platform.core.persistence.PersistenceConstants.LOWEST_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import jakarta.validation.constraints.NotNull;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;

/**
 * Cursors for lists sorted by UUIDv7 ID, which is unique and follows creation time, so the last row's ID alone is a
 * stable cursor. A cursor is a direction byte and the ID's 16 bytes in base64url, 23 characters; one read in the other
 * direction is refused. A page query reads the IDs strictly inside {@code bounds}, ordered by {@code sort}, limited to
 * {@code fetchSize} rows. Static, so the constraints are documentation and the {@code Guards} checks enforce them.
 */
public final class IdCursors {

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    /**
     * Not instantiable.
     */
    private IdCursors() {
    }

    /**
     * Returns the IDs {@code pageRequest}'s page may hold: above its cursor's ID when ascending, below it when
     * descending, and every ID for the first page.
     *
     * @param pageRequest the page asked for
     * @return the exclusive bounds
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code pageRequest} is null, or its cursor
     *                         is not an ID cursor or was read in the other direction
     */
    public static IdRange bounds(@NotNull CursorPageRequest pageRequest) {
        Guards.requireNonNull(pageRequest, FIELD_PAGE_REQUEST);
        String cursor = pageRequest.cursor();
        if (Objects.isNull(cursor)) {
            return new IdRange(LOWEST_ID, HIGHEST_ID);
        }
        UUID last = decode(cursor, pageRequest.direction());
        return pageRequest.direction() == SortDirection.ASC
                ? new IdRange(last, HIGHEST_ID)
                : new IdRange(LOWEST_ID, last);
    }

    /**
     * Returns the order of {@code pageRequest}'s page: by ID, in its direction.
     *
     * @param pageRequest the page asked for
     * @return the sort to pass to the page query
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code pageRequest} is null
     */
    public static Sort sort(@NotNull CursorPageRequest pageRequest) {
        Guards.requireNonNull(pageRequest, FIELD_PAGE_REQUEST);
        return Sort.by(Sort.Direction.valueOf(pageRequest.direction().name()), ID_ATTRIBUTE);
    }

    /**
     * Turns the rows a query fetched with {@code pageRequest.fetchSize()} into the page: the first {@code size} rows,
     * and a cursor at the last of them when the extra row shows another page follows.
     *
     * @param fetched     the rows, in sort order
     * @param pageRequest the page asked for
     * @param idOf        returns a row's ID, the sort key
     * @param <T>         the row type
     * @return the page
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when an argument is null
     */
    public static <T> CursorPage<T> page(
            @NotNull List<T> fetched,
            @NotNull CursorPageRequest pageRequest,
            @NotNull Function<? super T, UUID> idOf) {
        Guards.requireNonNull(fetched, FIELD_ITEMS);
        Guards.requireNonNull(pageRequest, FIELD_PAGE_REQUEST);
        Guards.requireNonNull(idOf, FIELD_ID_OF);
        if (fetched.size() <= pageRequest.size()) {
            return CursorPage.last(fetched);
        }
        List<T> items = fetched.subList(0, pageRequest.size());
        UUID last = idOf.apply(items.getLast());
        return CursorPage.of(items, encode(last, pageRequest.direction()));
    }

    /**
     * Encodes {@code id}, read in {@code direction}, as a cursor.
     *
     * @param id        the last row's ID
     * @param direction the direction the list is read in
     * @return the direction byte and the ID's bytes in base64url, without padding
     */
    private static String encode(UUID id, SortDirection direction) {
        byte[] bytes = ByteBuffer.allocate(ID_CURSOR_BYTES)
                .put(codeOf(direction))
                .put(UuidBytes.toBytes(id))
                .array();
        return ENCODER.encodeToString(bytes);
    }

    /**
     * Decodes {@code cursor} back to the ID it holds, checking it was read in {@code direction}.
     *
     * @param cursor    a cursor from {@code page}
     * @param direction the direction the list is read in now
     * @return the ID
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code cursor} is not base64url, does not
     *                         hold a direction byte and an ID, or was read in the other direction
     */
    private static UUID decode(String cursor, SortDirection direction) {
        byte[] bytes;
        try {
            bytes = DECODER.decode(cursor);
        } catch (IllegalArgumentException e) {
            throw invalidCursor(e);
        }
        if (bytes.length != ID_CURSOR_BYTES || bytes[0] != codeOf(direction)) {
            throw invalidCursor(null);
        }
        return UuidBytes.fromBytes(Arrays.copyOfRange(bytes, 1, ID_CURSOR_BYTES));
    }

    /**
     * Returns the cursor byte that records {@code direction}.
     *
     * @param direction the direction
     * @return {@code ASC_CURSOR_CODE} or {@code DESC_CURSOR_CODE}
     */
    private static byte codeOf(SortDirection direction) {
        return direction == SortDirection.ASC ? ASC_CURSOR_CODE : DESC_CURSOR_CODE;
    }

    /**
     * Returns the error for a cursor this list can't continue from.
     *
     * @param cause the decoding failure, if any
     * @return the {@code COMMON_VALIDATION_FAILED} error
     */
    private static CrateoException invalidCursor(@Nullable Throwable cause) {
        return new CrateoException(CommonErrorCode.VALIDATION_FAILED, String.format(MSG_INVALID_FORMAT, FIELD_CURSOR),
                cause);
    }
}
