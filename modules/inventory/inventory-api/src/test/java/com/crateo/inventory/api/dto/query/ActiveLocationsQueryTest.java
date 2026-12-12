package com.crateo.inventory.api.dto.query;

import static com.crateo.inventory.api.InventoryApiConstants.MAX_LOCATION_IDS;
import static com.crateo.inventory.api.InventoryApiConstants.MIN_LOCATION_IDS;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_IDS;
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
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ActiveLocationsQuery}: required components, the size bounds and the defensive copy.
 */
class ActiveLocationsQueryTest {

    private static final UUID BUSINESS_ID = Ids.newId();

    /**
     * Verifies the query keeps its business ID and an equal copy of the IDs.
     */
    @Test
    void keepsComponents() {
        Set<UUID> locationIds = Set.of(Ids.newId(), Ids.newId());

        ActiveLocationsQuery query = new ActiveLocationsQuery(BUSINESS_ID, locationIds);

        assertThat(query.businessId()).isEqualTo(BUSINESS_ID);
        assertThat(query.locationIds()).isEqualTo(locationIds);
    }

    /**
     * Verifies exactly {@code MAX_LOCATION_IDS} IDs are accepted.
     */
    @Test
    void acceptsMaximumSize() {
        assertThat(new ActiveLocationsQuery(BUSINESS_ID, ids(MAX_LOCATION_IDS)).locationIds())
                .hasSize(MAX_LOCATION_IDS);
    }

    /**
     * Verifies one ID over {@code MAX_LOCATION_IDS} is rejected with {@code MSG_BETWEEN}.
     */
    @Test
    void rejectsOverMaximumSize() {
        int size = MAX_LOCATION_IDS + 1;

        assertValidationFailure(() -> new ActiveLocationsQuery(BUSINESS_ID, ids(size)),
                String.format(MSG_BETWEEN, FIELD_LOCATION_IDS, MIN_LOCATION_IDS, MAX_LOCATION_IDS, size));
    }

    /**
     * Verifies an empty set is rejected with {@code MSG_BETWEEN}.
     */
    @Test
    void rejectsEmptySet() {
        assertValidationFailure(() -> new ActiveLocationsQuery(BUSINESS_ID, Set.of()),
                String.format(MSG_BETWEEN, FIELD_LOCATION_IDS, MIN_LOCATION_IDS, MAX_LOCATION_IDS, 0));
    }

    /**
     * Verifies a {@code null} business ID or set is rejected with {@code MSG_REQUIRED} naming that component.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullComponents() {
        assertValidationFailure(() -> new ActiveLocationsQuery(null, Set.of(Ids.newId())),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new ActiveLocationsQuery(BUSINESS_ID, null),
                String.format(MSG_REQUIRED, FIELD_LOCATION_IDS));
    }

    /**
     * Verifies a {@code null} ID inside the set fails with {@code NullPointerException}, as documented.
     */
    @Test
    void rejectsNullElement() {
        Set<UUID> locationIds = new HashSet<>();
        locationIds.add(null);

        assertThatThrownBy(() -> new ActiveLocationsQuery(BUSINESS_ID, locationIds))
                .isInstanceOf(NullPointerException.class);
    }

    /**
     * Verifies the kept set is unmodifiable and does not follow later changes to the caller's set.
     */
    @Test
    void keepsAnUnmodifiableCopy() {
        Set<UUID> locationIds = new HashSet<>(Set.of(Ids.newId()));

        ActiveLocationsQuery query = new ActiveLocationsQuery(BUSINESS_ID, locationIds);
        locationIds.add(Ids.newId());
        Set<UUID> kept = query.locationIds();
        UUID extra = Ids.newId();

        assertThat(kept).hasSize(MIN_LOCATION_IDS);
        assertThatThrownBy(() -> kept.add(extra)).isInstanceOf(UnsupportedOperationException.class);
    }

    /**
     * Builds {@code count} fresh IDs.
     *
     * @param count how many
     * @return the IDs
     */
    private static Set<UUID> ids(int count) {
        return Stream.generate(Ids::newId).limit(count).collect(Collectors.toSet());
    }

    /**
     * Asserts {@code call} fails with {@code COMMON_VALIDATION_FAILED} and {@code detail}.
     *
     * @param call   the call expected to fail
     * @param detail the expected message
     */
    private static void assertValidationFailure(ThrowingCallable call, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
