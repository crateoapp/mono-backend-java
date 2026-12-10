package com.crateo.auth.core.model;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code MembershipGrant}: the constructor without {@code authVersion} and reading the role back.
 */
class MembershipGrantTest {

    private static final String UNKNOWN_ROLE = "JANITOR";

    private final UUID businessId = Ids.newId();
    private final UUID locationId = Ids.newId();

    /**
     * Verifies the three-argument constructor, as {@code findGrants} builds it, leaves {@code authVersion} empty.
     */
    @Test
    void withoutAuthVersionLeavesItNull() {
        MembershipGrant grant = new MembershipGrant(businessId, locationId, Role.MANAGER.name());

        assertThat(grant.businessId()).isEqualTo(businessId);
        assertThat(grant.locationId()).isEqualTo(locationId);
        assertThat(grant.authVersion()).isNull();
    }

    /**
     * Verifies the four-argument constructor, as {@code findSessionGrants} builds it, keeps {@code authVersion}.
     */
    @Test
    void withAuthVersionKeepsIt() {
        MembershipGrant grant = new MembershipGrant(businessId, locationId, Role.MANAGER.name(), AUTH_VERSION);

        assertThat(grant.authVersion()).isEqualTo(AUTH_VERSION);
    }

    /**
     * Verifies {@code role} reads the stored name back as the {@code Role}.
     */
    @Test
    void roleReadsStoredName() {
        MembershipGrant grant = new MembershipGrant(businessId, locationId, Role.ACCOUNTANT.name());

        assertThat(grant.role()).isEqualTo(Role.ACCOUNTANT);
    }

    /**
     * Verifies a stored name that is no {@code Role}, a corrupt row, fails with {@code IllegalArgumentException}.
     */
    @Test
    void roleRejectsUnknownName() {
        MembershipGrant grant = new MembershipGrant(businessId, locationId, UNKNOWN_ROLE);

        assertThatIllegalArgumentException().isThrownBy(grant::role);
    }
}
