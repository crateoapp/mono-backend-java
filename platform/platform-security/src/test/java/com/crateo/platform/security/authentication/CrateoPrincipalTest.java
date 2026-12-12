package com.crateo.platform.security.authentication;

import static com.crateo.platform.security.testsupport.SecurityFixtures.AUTH_VERSION;
import static com.crateo.platform.security.testsupport.SecurityFixtures.EMAIL;
import static com.crateo.platform.security.testsupport.SecurityFixtures.FIRST_NAME;
import static com.crateo.platform.security.testsupport.SecurityFixtures.LAST_NAME;
import static com.crateo.platform.security.testsupport.SecurityFixtures.LOCATION_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.OTHER_NAMES;
import static com.crateo.platform.security.testsupport.SecurityFixtures.OWNER_EVERYWHERE;
import static com.crateo.platform.security.testsupport.SecurityFixtures.TENANT;
import static com.crateo.platform.security.testsupport.SecurityFixtures.USER_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.expectValidationFailure;
import static com.crateo.platform.security.testsupport.SecurityFixtures.principal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Tests that {@code CrateoPrincipal} checks every component, keeps its own, unmodifiable copy of the {@code acl}, and
 * keeps personal data out of {@code toString}.
 */
class CrateoPrincipalTest {

    private static final long NEGATIVE_VERSION = -1L;
    private static final String BLANK = " ";

    /**
     * Verifies a later change to the caller's map does not reach the principal, and the principal's map can't be
     * changed.
     */
    @Test
    void keepsUnmodifiableCopyOfAcl() {
        String location = LOCATION_ID.toString();
        Map<String, Role> acl = new HashMap<>(OWNER_EVERYWHERE);
        CrateoPrincipal principal = principal(acl);
        Map<String, Role> kept = principal.acl();
        acl.put(location, Role.SALES);

        assertThat(kept).isEqualTo(OWNER_EVERYWHERE);
        assertThatThrownBy(() -> kept.put(location, Role.SALES))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    /**
     * Verifies other names are optional and kept when given.
     */
    @Test
    void otherNamesAreOptional() {
        CrateoPrincipal principal = new CrateoPrincipal(USER_ID, TENANT, OWNER_EVERYWHERE, AUTH_VERSION, FIRST_NAME,
                LAST_NAME, OTHER_NAMES, EMAIL);

        assertThat(principal.otherNames()).isEqualTo(OTHER_NAMES);
        assertThat(principal().otherNames()).isNull();
    }

    /**
     * Verifies each invalid component is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void invalidComponentsAreRefused() {
        Map<String, Role> empty = Map.of();

        expectValidationFailure(() -> accessOnly(null, TENANT, OWNER_EVERYWHERE, AUTH_VERSION));
        expectValidationFailure(() -> accessOnly(USER_ID, null, OWNER_EVERYWHERE, AUTH_VERSION));
        expectValidationFailure(() -> accessOnly(USER_ID, TENANT, null, AUTH_VERSION));
        expectValidationFailure(() -> accessOnly(USER_ID, TENANT, empty, AUTH_VERSION));
        expectValidationFailure(() -> accessOnly(USER_ID, TENANT, OWNER_EVERYWHERE, NEGATIVE_VERSION));
        expectValidationFailure(() -> new CrateoPrincipal(USER_ID, TENANT, OWNER_EVERYWHERE, AUTH_VERSION, BLANK,
                LAST_NAME, null, EMAIL));
        expectValidationFailure(() -> new CrateoPrincipal(USER_ID, TENANT, OWNER_EVERYWHERE, AUTH_VERSION,
                FIRST_NAME, BLANK, null, EMAIL));
        expectValidationFailure(() -> new CrateoPrincipal(USER_ID, TENANT, OWNER_EVERYWHERE, AUTH_VERSION,
                FIRST_NAME, LAST_NAME, null, BLANK));
    }

    /**
     * Verifies {@code toString} leaves out the names and email.
     */
    @Test
    void toStringLeavesOutPersonalData() {
        String text = new CrateoPrincipal(USER_ID, TENANT, OWNER_EVERYWHERE, AUTH_VERSION, FIRST_NAME, LAST_NAME,
                OTHER_NAMES, EMAIL).toString();

        assertThat(text).contains(USER_ID.toString()).doesNotContain(FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL);
    }

    /**
     * Builds a principal with valid names and email, varying only the access components.
     *
     * @param userId      the user
     * @param tenant      the business
     * @param acl         the role per location
     * @param authVersion the authorization version
     * @return the principal
     */
    private static CrateoPrincipal accessOnly(UUID userId, TenantId tenant, Map<String, Role> acl, long authVersion) {
        return new CrateoPrincipal(userId, tenant, acl, authVersion, FIRST_NAME, LAST_NAME, null, EMAIL);
    }
}
