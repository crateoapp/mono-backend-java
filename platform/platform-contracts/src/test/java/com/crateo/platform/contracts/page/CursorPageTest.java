package com.crateo.platform.contracts.page;

import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.CrateoAssertions.assertValidationFailure;
import static com.crateo.platform.contracts.page.PageConstants.FIELD_ITEMS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code CursorPage}: next-cursor handling and the immutable copy of {@code items}.
 */
class CursorPageTest {

    private static final String FIRST = "first";
    private static final String SECOND = "second";
    private static final String THIRD = "third";
    private static final String NEXT_CURSOR = "eyJpZCI6IjAxOTAifQ";

    /**
     * Verifies {@code of} keeps the items and next cursor, and {@code hasNext} is {@code true}.
     */
    @Test
    void ofHasNextPage() {
        CursorPage<String> page = CursorPage.of(List.of(FIRST, SECOND), NEXT_CURSOR);

        assertThat(page.items()).containsExactly(FIRST, SECOND);
        assertThat(page.nextCursor()).isEqualTo(NEXT_CURSOR);
        assertThat(page.hasNext()).isTrue();
    }

    /**
     * Verifies {@code last} has no next cursor.
     */
    @Test
    void lastHasNoNextPage() {
        CursorPage<String> page = CursorPage.last(List.of(FIRST));

        assertThat(page.nextCursor()).isNull();
        assertThat(page.hasNext()).isFalse();
    }

    /**
     * Verifies {@code empty} has no items and no next cursor.
     */
    @Test
    void emptyHasNothing() {
        CursorPage<String> page = CursorPage.empty();

        assertThat(page.items()).isEmpty();
        assertThat(page.hasNext()).isFalse();
    }

    /**
     * Verifies {@code items} is a copy: later changes to the source list don't leak in, and it can't be modified.
     */
    @Test
    void itemsAreAnImmutableCopy() {
        List<String> source = new ArrayList<>(List.of(FIRST, SECOND));
        CursorPage<String> page = CursorPage.last(source);

        source.add(THIRD);

        List<String> items = page.items();

        assertThat(items).containsExactly(FIRST, SECOND);
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> items.add(THIRD));
    }

    /**
     * Verifies {@code null} items are rejected with {@code MSG_REQUIRED}.
     */
    @Test
    void rejectsNullItems() {
        assertValidationFailure(() -> CursorPage.last(null), String.format(MSG_REQUIRED, FIELD_ITEMS));
    }

    /**
     * Verifies a {@code null} element is rejected, as documented, with a {@code NullPointerException}.
     */
    @Test
    void rejectsNullElement() {
        List<String> withNull = Arrays.asList(FIRST, null);

        assertThatExceptionOfType(NullPointerException.class).isThrownBy(() -> CursorPage.last(withNull));
    }
}
