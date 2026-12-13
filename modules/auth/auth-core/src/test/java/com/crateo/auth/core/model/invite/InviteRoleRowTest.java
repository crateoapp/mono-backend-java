package com.crateo.auth.core.model.invite;

import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code InviteRoleRow}: reading the stored role name back as a {@code Role}.
 */
class InviteRoleRowTest {

    /**
     * Verifies {@code role} reads the stored name back as the {@code Role}.
     */
    @Test
    void roleReadsStoredName() {
        assertThat(new InviteRoleRow(Ids.newId(), Ids.newId(), Role.ACCOUNTANT.name()).role())
                .isEqualTo(Role.ACCOUNTANT);
    }
}
