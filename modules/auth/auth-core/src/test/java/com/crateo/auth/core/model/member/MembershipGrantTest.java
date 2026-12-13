package com.crateo.auth.core.model.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code MembershipGrant}: reading the stored role name back as a {@code Role}.
 */
class MembershipGrantTest {

    private static final String UNKNOWN_ROLE = "JANITOR";

    private final UUID businessId = Ids.newId();
    private final UUID locationId = Ids.newId();

    /**
     * Verifies {@code role} reads the stored name back as the {@code Role}, and the other components are kept.
     */
    @Test
    void roleReadsStoredName() {
        MembershipGrant grant = new MembershipGrant(businessId, locationId, Role.ACCOUNTANT.name());

        assertThat(grant.role()).isEqualTo(Role.ACCOUNTANT);
        assertThat(grant.businessId()).isEqualTo(businessId);
        assertThat(grant.locationId()).isEqualTo(locationId);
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
