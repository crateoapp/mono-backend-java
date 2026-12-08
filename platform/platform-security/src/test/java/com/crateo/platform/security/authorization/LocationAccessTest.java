package com.crateo.platform.security.authorization;

import static com.crateo.platform.security.testsupport.SecurityFixtures.LOCATION_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.expectValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Tests {@code LocationAccess}: every location, some, or none, and which locations each allows.
 */
class LocationAccessTest {

    private static final UUID OTHER_LOCATION = UUID.fromString("0190a1b2-0000-7000-8000-00000000000b");

    /**
     * Verifies access to every location allows any location, but never a null one.
     */
    @Test
    void allAllowsEveryLocation() {
        LocationAccess access = LocationAccess.all();

        assertThat(access.allLocations()).isTrue();
        assertThat(access.locationIds()).isEmpty();
        assertThat(access.allows(LOCATION_ID)).isTrue();
        assertThat(access.allows(null)).isFalse();
        assertThat(access.none()).isFalse();
    }

    /**
     * Verifies access to some locations allows only those.
     */
    @Test
    void onlyAllowsListedLocations() {
        LocationAccess access = LocationAccess.only(Set.of(LOCATION_ID));

        assertThat(access.allLocations()).isFalse();
        assertThat(access.allows(LOCATION_ID)).isTrue();
        assertThat(access.allows(OTHER_LOCATION)).isFalse();
        assertThat(access.allows(null)).isFalse();
        assertThat(access.none()).isFalse();
    }

    /**
     * Verifies access to no location allows none and says so.
     */
    @Test
    void emptyAllowsNothing() {
        LocationAccess access = LocationAccess.only(Set.of());

        assertThat(access.allows(LOCATION_ID)).isFalse();
        assertThat(access.none()).isTrue();
    }

    /**
     * Verifies a later change to the caller's set does not reach the access, and its set can't be changed.
     */
    @Test
    void keepsUnmodifiableCopy() {
        Set<UUID> ids = new HashSet<>(Set.of(LOCATION_ID));
        LocationAccess access = LocationAccess.only(ids);
        Set<UUID> kept = access.locationIds();
        ids.add(OTHER_LOCATION);

        assertThat(kept).containsExactly(LOCATION_ID);
        assertThatThrownBy(() -> kept.add(OTHER_LOCATION)).isInstanceOf(UnsupportedOperationException.class);
    }

    /**
     * Verifies a null set is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void nullLocationsAreRefused() {
        expectValidationFailure(() -> LocationAccess.only(null));
    }
}
