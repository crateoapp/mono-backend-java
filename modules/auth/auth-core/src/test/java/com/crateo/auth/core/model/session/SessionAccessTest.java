package com.crateo.auth.core.model.session;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.user.UserConstants.FIELD_IDENTITY;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static com.crateo.platform.security.SecurityConstants.FIELD_ACL;
import static com.crateo.platform.security.SecurityConstants.FIELD_AUTH_VERSION;
import static com.crateo.platform.security.SecurityConstants.MIN_ACL_ENTRIES;
import static com.crateo.platform.security.SecurityConstants.MIN_AUTH_VERSION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code SessionAccess}: the checks on every component, including {@code identity}, and the
 * unmodifiable copy of {@code acl}.
 */
class SessionAccessTest {

    private static final long NEGATIVE_AUTH_VERSION = MIN_AUTH_VERSION - 1;
    private static final int EMPTY = 0;

    private final UUID userId = Ids.newId();
    private final TenantId tenantId = TenantId.of(Ids.newId());
    private final Map<String, Role> acl = Map.of(ALL_LOCATIONS, Role.OWNER);

    /**
     * Verifies the components are kept and {@code acl} is a copy that later changes and callers can't modify.
     */
    @Test
    void keepsComponentsAndCopiesAcl() {
        Map<String, Role> source = new HashMap<>(acl);

        SessionAccess access = new SessionAccess(userId, tenantId, source, AUTH_VERSION, identity());
        source.put(Ids.newId().toString(), Role.SALES);
        Map<String, Role> kept = access.acl();

        assertThat(access.userId()).isEqualTo(userId);
        assertThat(access.tenantId()).isEqualTo(tenantId);
        assertThat(access.authVersion()).isEqualTo(AUTH_VERSION);
        assertThat(access.identity()).isEqualTo(identity());
        assertThat(kept).isEqualTo(acl);
        assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> kept.put(ALL_LOCATIONS, Role.SALES));
    }

    /**
     * Verifies a {@code null} user is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    void rejectsNullUser() {
        assertValidationFailure(() -> new SessionAccess(null, tenantId, acl, AUTH_VERSION, identity()),
                String.format(MSG_REQUIRED, FIELD_USER_ID));
    }

    /**
     * Verifies a {@code null} tenant is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    void rejectsNullTenant() {
        assertValidationFailure(() -> new SessionAccess(userId, null, acl, AUTH_VERSION, identity()),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
    }

    /**
     * Verifies a {@code null} {@code acl} is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    void rejectsNullAcl() {
        assertValidationFailure(() -> new SessionAccess(userId, tenantId, null, AUTH_VERSION, identity()),
                String.format(MSG_REQUIRED, FIELD_ACL));
    }

    /**
     * Verifies an empty {@code acl} is rejected with {@code MSG_AT_LEAST}.
     */
    @Test
    void rejectsEmptyAcl() {
        Map<String, Role> none = Map.of();

        assertValidationFailure(() -> new SessionAccess(userId, tenantId, none, AUTH_VERSION, identity()),
                String.format(MSG_AT_LEAST, FIELD_ACL, MIN_ACL_ENTRIES, EMPTY));
    }

    /**
     * Verifies a negative {@code authVersion} is rejected with {@code MSG_AT_LEAST}.
     */
    @Test
    void rejectsNegativeAuthVersion() {
        assertValidationFailure(() -> new SessionAccess(userId, tenantId, acl, NEGATIVE_AUTH_VERSION, identity()),
                String.format(MSG_AT_LEAST, FIELD_AUTH_VERSION, MIN_AUTH_VERSION, NEGATIVE_AUTH_VERSION));
    }

    /**
     * Verifies a {@code null} {@code identity} is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    void rejectsNullIdentity() {
        assertValidationFailure(() -> new SessionAccess(userId, tenantId, acl, AUTH_VERSION, null),
                String.format(MSG_REQUIRED, FIELD_IDENTITY));
    }
}
