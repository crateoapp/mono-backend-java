package com.crateo.auth.core.model.member;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.member.MemberConstants.FIELD_MEMBER;
import static com.crateo.auth.core.constant.role.RoleConstants.FIELD_ROLES;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ListedMember}: the checks its constructor makes and the copy of the roles.
 */
class ListedMemberTest {

    private final MemberRow row = new MemberRow(Ids.newId(), Ids.newId(), FIRST_NAME, LAST_NAME, null, EMAIL,
            MembershipStatus.ACTIVE.name(), NOW);

    /**
     * Verifies a missing row or role list is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesMissingParts() {
        assertValidationFailure(() -> new ListedMember(null, List.of()), String.format(MSG_REQUIRED, FIELD_MEMBER));
        assertValidationFailure(() -> new ListedMember(row, null), String.format(MSG_REQUIRED, FIELD_ROLES));
    }

    /**
     * Verifies the roles are copied, so a later change to the caller's list does not reach the record.
     */
    @Test
    void copiesRoles() {
        HeldRole held = new HeldRole(row.membershipId(), Ids.newId(), Role.SALES.name());
        List<HeldRole> roles = new ArrayList<>(List.of(held));

        ListedMember listed = new ListedMember(row, roles);
        roles.clear();

        assertThat(listed.roles()).containsExactly(held);
    }
}
