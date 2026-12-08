package com.crateo.platform.security.authorization;

import static com.crateo.platform.contracts.security.Permission.BUSINESS_MANAGE;
import static com.crateo.platform.contracts.security.Permission.PRODUCT_EDIT;
import static com.crateo.platform.contracts.security.Permission.SALES_ISSUE;
import static com.crateo.platform.contracts.security.Permission.STOCK_ADJUST;
import static com.crateo.platform.contracts.security.Permission.STOCK_RECEIVE;
import static com.crateo.platform.contracts.security.Permission.STOCK_VIEW;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static com.crateo.platform.security.testsupport.SecurityFixtures.LOCATION_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.OWNER_EVERYWHERE;
import static com.crateo.platform.security.testsupport.SecurityFixtures.authentication;
import static com.crateo.platform.security.testsupport.SecurityFixtures.expectValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.security.Role;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Tests the {@code authz} checks against the signed-in user's {@code acl}: a role for every location, different roles
 * at different locations, permissions held everywhere versus at assigned locations, and failing closed without a
 * user or a location.
 */
class AuthzTest {

    private static final UUID IKEJA = LOCATION_ID;
    private static final UUID APAPA = UUID.fromString("0190a1b2-0000-7000-8000-00000000000b");
    private static final String OTHER_USER = "someone";
    private static final String NO_CREDENTIALS = "";

    private final Authz authz = new Authz();

    /**
     * Clears the security context, so no test sees another's user.
     */
    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    /**
     * Verifies an Owner of every location may do everything, everywhere.
     */
    @Test
    void ownerEverywhereMayDoEverything() {
        signIn(OWNER_EVERYWHERE);

        assertThat(authz.can(BUSINESS_MANAGE)).isTrue();
        assertThat(authz.can(STOCK_ADJUST, APAPA)).isTrue();
        assertThat(authz.locations(STOCK_ADJUST)).isEqualTo(LocationAccess.all());
    }

    /**
     * Verifies a user holding different roles at different locations acts with each role only where they hold it.
     */
    @Test
    void eachRoleActsOnlyWhereHeld() {
        signIn(Map.of(IKEJA.toString(), Role.MANAGER, APAPA.toString(), Role.SALES));

        assertThat(authz.can(STOCK_ADJUST, IKEJA)).isTrue();
        assertThat(authz.can(STOCK_ADJUST, APAPA)).isFalse();
        assertThat(authz.can(SALES_ISSUE, APAPA)).isTrue();
        assertThat(authz.locations(STOCK_ADJUST)).isEqualTo(LocationAccess.only(Set.of(IKEJA)));
        assertThat(authz.locations(SALES_ISSUE)).isEqualTo(LocationAccess.only(Set.of(IKEJA, APAPA)));
    }

    /**
     * Verifies a permission a role holds everywhere reaches locations the user is not assigned to.
     */
    @Test
    void permissionHeldEverywhereReachesUnassignedLocations() {
        signIn(Map.of(IKEJA.toString(), Role.PROCUREMENT));

        assertThat(authz.can(STOCK_VIEW, APAPA)).isTrue();
        assertThat(authz.locations(STOCK_VIEW)).isEqualTo(LocationAccess.all());
        assertThat(authz.can(STOCK_RECEIVE, IKEJA)).isTrue();
        assertThat(authz.can(STOCK_RECEIVE, APAPA)).isFalse();
    }

    /**
     * Verifies a role held for every location reaches every location, even with a permission it holds only at
     * assigned locations.
     */
    @Test
    void roleHeldForEveryLocationReachesAll() {
        signIn(Map.of(ALL_LOCATIONS, Role.MANAGER));

        assertThat(authz.can(STOCK_ADJUST, APAPA)).isTrue();
        assertThat(authz.locations(STOCK_ADJUST)).isEqualTo(LocationAccess.all());
    }

    /**
     * Verifies a permission no role of the user holds is refused, with or without a location, and reaches nowhere.
     */
    @Test
    void permissionNotHeldIsRefused() {
        signIn(Map.of(IKEJA.toString(), Role.SALES));

        assertThat(authz.can(BUSINESS_MANAGE)).isFalse();
        assertThat(authz.can(PRODUCT_EDIT, IKEJA)).isFalse();
        assertThat(authz.locations(STOCK_ADJUST).none()).isTrue();
    }

    /**
     * Verifies a check without a location to act on is refused, even for an Owner.
     */
    @Test
    void missingLocationIsRefused() {
        signIn(OWNER_EVERYWHERE);

        assertThat(authz.can(STOCK_ADJUST, null)).isFalse();
    }

    /**
     * Verifies nothing is allowed when no user is signed in.
     */
    @Test
    void nothingIsAllowedWithoutUser() {
        assertThat(authz.can(PRODUCT_EDIT)).isFalse();
        assertThat(authz.can(STOCK_ADJUST, IKEJA)).isFalse();
        assertThat(authz.locations(STOCK_VIEW).none()).isTrue();
    }

    /**
     * Verifies nothing is allowed for any other kind of authentication.
     */
    @Test
    void nothingIsAllowedForOtherAuthentication() {
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken(OTHER_USER, NO_CREDENTIALS));

        assertThat(authz.can(PRODUCT_EDIT)).isFalse();
        assertThat(authz.can(STOCK_ADJUST, IKEJA)).isFalse();
    }

    /**
     * Verifies a null permission is refused by every check.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void nullPermissionIsRefused() {
        expectValidationFailure(() -> authz.can(null));
        expectValidationFailure(() -> authz.can(null, IKEJA));
        expectValidationFailure(() -> authz.locations(null));
    }

    /**
     * Signs in a user holding the roles in {@code acl}.
     *
     * @param acl the role per location key
     */
    private static void signIn(Map<String, Role> acl) {
        SecurityContextHolder.getContext().setAuthentication(authentication(acl));
    }
}
