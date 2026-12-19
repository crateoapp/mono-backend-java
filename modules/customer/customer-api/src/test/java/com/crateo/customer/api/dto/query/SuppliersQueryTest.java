package com.crateo.customer.api.dto.query;

import static com.crateo.customer.api.CustomerApiConstants.FIELD_SUPPLIER_IDS;
import static com.crateo.customer.api.CustomerApiConstants.MAX_SUPPLIER_IDS;
import static com.crateo.customer.api.CustomerApiConstants.MIN_SUPPLIER_IDS;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code SuppliersQuery}: the business and IDs it keeps, and the arguments it refuses.
 */
class SuppliersQueryTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final int NO_IDS = 0;

    /**
     * Verifies the query keeps its business and IDs, from one ID up to {@code MAX_SUPPLIER_IDS}.
     */
    @Test
    void keepsTheBusinessAndIds() {
        Set<UUID> one = Set.of(Ids.newId());
        Set<UUID> most = ids(MAX_SUPPLIER_IDS);

        assertThat(new SuppliersQuery(BUSINESS_ID, one).supplierIds()).isEqualTo(one);
        assertThat(new SuppliersQuery(BUSINESS_ID, most).supplierIds()).isEqualTo(most);
        assertThat(new SuppliersQuery(BUSINESS_ID, one).businessId()).isEqualTo(BUSINESS_ID);
    }

    /**
     * Verifies the IDs are an unmodifiable copy, so changing the caller's set later changes nothing.
     */
    @Test
    void keepsAnUnmodifiableCopy() {
        UUID first = Ids.newId();
        Set<UUID> given = new HashSet<>(Set.of(first));

        SuppliersQuery query = new SuppliersQuery(BUSINESS_ID, given);
        given.add(Ids.newId());

        assertThat(query.supplierIds()).containsExactly(first);
        assertThatThrownBy(() -> query.supplierIds().add(Ids.newId()))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    /**
     * Verifies a {@code null} business or ID set is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertFailure(catchThrowable(() -> new SuppliersQuery(null, ids(1))),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertFailure(catchThrowable(() -> new SuppliersQuery(BUSINESS_ID, null)),
                String.format(MSG_REQUIRED, FIELD_SUPPLIER_IDS));
    }

    /**
     * Verifies no IDs, and more than {@code MAX_SUPPLIER_IDS}, are rejected with {@code MSG_BETWEEN}.
     */
    @Test
    void rejectsTooFewOrTooManyIds() {
        Set<UUID> tooMany = ids(MAX_SUPPLIER_IDS + 1);

        assertFailure(catchThrowable(() -> new SuppliersQuery(BUSINESS_ID, Set.of())),
                String.format(MSG_BETWEEN, FIELD_SUPPLIER_IDS, MIN_SUPPLIER_IDS, MAX_SUPPLIER_IDS, NO_IDS));
        assertFailure(catchThrowable(() -> new SuppliersQuery(BUSINESS_ID, tooMany)),
                String.format(MSG_BETWEEN, FIELD_SUPPLIER_IDS, MIN_SUPPLIER_IDS, MAX_SUPPLIER_IDS,
                        MAX_SUPPLIER_IDS + 1));
    }

    /**
     * Builds {@code count} different IDs.
     *
     * @param count how many
     * @return the IDs
     */
    private static Set<UUID> ids(int count) {
        return IntStream.range(0, count).mapToObj(i -> Ids.newId()).collect(Collectors.toSet());
    }

    /**
     * Asserts {@code thrown} is a {@code CrateoException} with {@code COMMON_VALIDATION_FAILED} and {@code detail}.
     *
     * @param thrown what the call threw
     * @param detail the expected message
     */
    private static void assertFailure(Throwable thrown, String detail) {
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
