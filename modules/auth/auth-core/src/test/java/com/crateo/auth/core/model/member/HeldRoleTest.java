package com.crateo.auth.core.model.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code HeldRole}: reading the stored role name back as a {@code Role}.
 */
class HeldRoleTest {

    private static final String UNKNOWN_ROLE = "JANITOR";

    private final UUID membershipId = Ids.newId();
    private final UUID locationId = Ids.newId();

    /**
     * Verifies {@code role} reads the stored name back as the {@code Role}, and the other components are kept.
     */
    @Test
    void roleReadsStoredName() {
        HeldRole held = new HeldRole(membershipId, locationId, Role.MANAGER.name());

        assertThat(held.role()).isEqualTo(Role.MANAGER);
        assertThat(held.membershipId()).isEqualTo(membershipId);
        assertThat(held.locationId()).isEqualTo(locationId);
    }

    /**
     * Verifies a stored name that is no {@code Role}, a corrupt row, fails with {@code IllegalArgumentException}.
     */
    @Test
    void roleRejectsUnknownName() {
        HeldRole held = new HeldRole(membershipId, locationId, UNKNOWN_ROLE);

        assertThatIllegalArgumentException().isThrownBy(held::role);
    }
}
