package com.crateo.platform.security.authentication;

import static com.crateo.platform.security.testsupport.SecurityFixtures.AUTH_VERSION;
import static com.crateo.platform.security.testsupport.SecurityFixtures.LOCATION_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.OWNER_EVERYWHERE;
import static com.crateo.platform.security.testsupport.SecurityFixtures.TENANT;
import static com.crateo.platform.security.testsupport.SecurityFixtures.USER_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.expectValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.security.Role;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Tests that {@code CrateoPrincipal} checks every component and keeps its own, unmodifiable copy of the {@code acl}.
 */
class CrateoPrincipalTest {

    private static final long NEGATIVE_VERSION = -1L;

    /**
     * Verifies a later change to the caller's map does not reach the principal, and the principal's map can't be
     * changed.
     */
    @Test
    void keepsUnmodifiableCopyOfAcl() {
        String location = LOCATION_ID.toString();
        Map<String, Role> acl = new HashMap<>(OWNER_EVERYWHERE);
        CrateoPrincipal principal = new CrateoPrincipal(USER_ID, TENANT, acl, AUTH_VERSION);
        Map<String, Role> kept = principal.acl();
        acl.put(location, Role.SALES);

        assertThat(kept).isEqualTo(OWNER_EVERYWHERE);
        assertThatThrownBy(() -> kept.put(location, Role.SALES))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    /**
     * Verifies each invalid component is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void invalidComponentsAreRefused() {
        Map<String, Role> empty = Map.of();

        expectValidationFailure(() -> new CrateoPrincipal(null, TENANT, OWNER_EVERYWHERE, AUTH_VERSION));
        expectValidationFailure(() -> new CrateoPrincipal(USER_ID, null, OWNER_EVERYWHERE, AUTH_VERSION));
        expectValidationFailure(() -> new CrateoPrincipal(USER_ID, TENANT, null, AUTH_VERSION));
        expectValidationFailure(() -> new CrateoPrincipal(USER_ID, TENANT, empty, AUTH_VERSION));
        expectValidationFailure(() -> new CrateoPrincipal(USER_ID, TENANT, OWNER_EVERYWHERE, NEGATIVE_VERSION));
    }
}
