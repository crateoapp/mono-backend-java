package com.crateo.inventory.api.dto.result;

import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_IDS;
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
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code FindActiveLocationsResult}.
 */
class FindActiveLocationsResultTest {

    /**
     * Verifies an empty result is allowed, since none of the asked-for IDs may match.
     */
    @Test
    void acceptsEmptySet() {
        assertThat(new FindActiveLocationsResult(Set.of()).locationIds()).isEmpty();
    }

    /**
     * Verifies the kept set is equal to the given one, unmodifiable, and does not follow later changes to it.
     */
    @Test
    void keepsAnUnmodifiableCopy() {
        UUID locationId = Ids.newId();
        Set<UUID> locationIds = new HashSet<>(Set.of(locationId));

        FindActiveLocationsResult result = new FindActiveLocationsResult(locationIds);
        locationIds.add(Ids.newId());
        Set<UUID> kept = result.locationIds();
        UUID extra = Ids.newId();

        assertThat(kept).containsExactly(locationId);
        assertThatThrownBy(() -> kept.add(extra)).isInstanceOf(UnsupportedOperationException.class);
    }

    /**
     * Verifies a {@code null} set is rejected with {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullSet() {
        Throwable thrown = catchThrowable(() -> new FindActiveLocationsResult(null));

        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(MSG_REQUIRED, FIELD_LOCATION_IDS));
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
