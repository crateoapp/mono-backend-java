package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.invite.InviteConstants.FIELD_INVITE;
import static com.crateo.auth.core.constant.role.RoleConstants.FIELD_ROLES;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ListedInvite}: the checks its constructor makes and the copy of the roles.
 */
class ListedInviteTest {

    private final InviteRow row = new InviteRow(Ids.newId(), EMAIL, InvitationStatus.PENDING.name(), Ids.newId(),
            FIRST_NAME, LAST_NAME, NOW);

    /**
     * Verifies a missing row or role list is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesMissingParts() {
        assertValidationFailure(() -> new ListedInvite(null, List.of()), String.format(MSG_REQUIRED, FIELD_INVITE));
        assertValidationFailure(() -> new ListedInvite(row, null), String.format(MSG_REQUIRED, FIELD_ROLES));
    }

    /**
     * Verifies the roles are copied, so a later change to the caller's list does not reach the record.
     */
    @Test
    void copiesRoles() {
        InviteRoleRow role = new InviteRoleRow(row.inviteId(), Ids.newId(), Role.SALES.name());
        List<InviteRoleRow> roles = new ArrayList<>(List.of(role));

        ListedInvite listed = new ListedInvite(row, roles);
        roles.clear();

        assertThat(listed.roles()).containsExactly(role);
    }
}
