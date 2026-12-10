package com.crateo.platform.contracts.response;

import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.CrateoAssertions.assertValidationFailure;
import static com.crateo.platform.contracts.response.ResponseConstants.FIELD_DATA;
import static com.crateo.platform.contracts.response.ResponseConstants.FIELD_MAPPER;
import static com.crateo.platform.contracts.response.ResponseConstants.FIELD_PAGE;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.page.CursorPage;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ApiPage}: building it from a {@code CursorPage}, with and without a mapper, and its null
 * checks.
 */
class ApiPageTest {

    private static final String FIRST = "first";
    private static final String SECOND = "second";
    private static final String NEXT_CURSOR = "eyJpZCI6IjAxOTAifQ";

    /**
     * Verifies {@code of} keeps the items in order and reports the next cursor.
     */
    @Test
    void ofKeepsItemsAndCursor() {
        ApiPage<String> body = ApiPage.of(CursorPage.of(List.of(FIRST, SECOND), NEXT_CURSOR));

        assertThat(body.data()).containsExactly(FIRST, SECOND);
        assertThat(body.page()).isEqualTo(PageMeta.after(NEXT_CURSOR));
    }

    /**
     * Verifies {@code of} on the last page reports no next cursor.
     */
    @Test
    void ofLastPageHasNoMore() {
        ApiPage<String> body = ApiPage.of(CursorPage.last(List.of(FIRST)));

        assertThat(body.page().nextCursor()).isNull();
        assertThat(body.page().hasMore()).isFalse();
    }

    /**
     * Verifies {@code of} with a mapper turns each item into its response item, in order, and keeps the cursor.
     */
    @Test
    void ofMapsEachItem() {
        ApiPage<Integer> body = ApiPage.of(CursorPage.of(List.of(FIRST, SECOND), NEXT_CURSOR), String::length);

        assertThat(body.data()).containsExactly(FIRST.length(), SECOND.length());
        assertThat(body.page().hasMore()).isTrue();
    }

    /**
     * Verifies {@code of} rejects a {@code null} page with {@code MSG_REQUIRED}.
     */
    @Test
    void ofRejectsNullPage() {
        assertValidationFailure(() -> ApiPage.of(null), String.format(MSG_REQUIRED, FIELD_PAGE));
    }

    /**
     * Verifies {@code of} with a mapper rejects a {@code null} page with {@code MSG_REQUIRED}.
     */
    @Test
    void ofWithMapperRejectsNullPage() {
        assertValidationFailure(() -> ApiPage.of(null, Function.identity()), String.format(MSG_REQUIRED, FIELD_PAGE));
    }

    /**
     * Verifies {@code of} rejects a {@code null} mapper with {@code MSG_REQUIRED}.
     */
    @Test
    void ofRejectsNullMapper() {
        CursorPage<String> page = CursorPage.last(List.of(FIRST));

        assertValidationFailure(() -> ApiPage.of(page, null), String.format(MSG_REQUIRED, FIELD_MAPPER));
    }

    /**
     * Verifies the constructor rejects {@code null} data with {@code MSG_REQUIRED}.
     */
    @Test
    void rejectsNullData() {
        PageMeta page = PageMeta.after(null);

        assertValidationFailure(() -> new ApiPage<String>(null, page), String.format(MSG_REQUIRED, FIELD_DATA));
    }

    /**
     * Verifies the constructor rejects a {@code null} page with {@code MSG_REQUIRED}.
     */
    @Test
    void rejectsNullPageMeta() {
        List<String> data = List.of(FIRST);

        assertValidationFailure(() -> new ApiPage<>(data, null), String.format(MSG_REQUIRED, FIELD_PAGE));
    }
}
