package com.crateo.auth.core.model.invite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code InvitedRole.role}, which reads the stored role name back as a {@code Role}.
 */
class InvitedRoleTest {

    private static final String UNKNOWN_ROLE = "JANITOR";

    /**
     * Verifies {@code role} returns the {@code Role} the stored name names.
     */
    @Test
    void readsRole() {
        assertThat(new InvitedRole(Ids.newId(), Role.SALES.name()).role()).isEqualTo(Role.SALES);
    }

    /**
     * Verifies a name that names no {@code Role}, which means a corrupt row, is refused.
     */
    @Test
    void refusesUnknownRoleName() {
        InvitedRole invitedRole = new InvitedRole(Ids.newId(), UNKNOWN_ROLE);

        assertThatIllegalArgumentException().isThrownBy(invitedRole::role);
    }
}
