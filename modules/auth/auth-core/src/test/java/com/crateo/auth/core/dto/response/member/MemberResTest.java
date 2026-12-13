package com.crateo.auth.core.dto.response.member;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.OTHER_NAMES;
import static com.crateo.auth.core.constant.member.MemberConstants.MEMBER_RESPONSE_TO_STRING_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.dto.response.role.RoleRes;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.member.HeldRole;
import com.crateo.auth.core.model.member.ListedMember;
import com.crateo.auth.core.model.member.MemberRow;
import com.crateo.auth.core.util.Emails;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code MemberRes}: mapping from a listed member, and a {@code toString} with the email masked and the
 * names left out.
 */
class MemberResTest {

    private final UUID userId = Ids.newId();
    private final UUID locationId = Ids.newId();

    /**
     * Verifies {@code MemberRes.from} copies the member's user, names, email, status, join time and roles.
     */
    @Test
    void memberMapsListedMember() {
        UUID membershipId = Ids.newId();
        MemberRow row = new MemberRow(membershipId, userId, FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL,
                MembershipStatus.ACTIVE.name(), NOW);
        ListedMember listed = new ListedMember(row, List.of(new HeldRole(membershipId, locationId,
                Role.MANAGER.name())));

        assertThat(MemberRes.from(listed)).isEqualTo(new MemberRes(userId, FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL,
                MembershipStatus.ACTIVE, NOW, List.of(new RoleRes(locationId, Role.MANAGER))));
    }

    /**
     * Verifies {@code MemberRes} prints the masked email and no names.
     */
    @Test
    void memberToStringMasksEmail() {
        List<RoleRes> roles = List.of(new RoleRes(null, Role.OWNER));
        MemberRes member = new MemberRes(userId, FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL, MembershipStatus.ACTIVE,
                NOW, roles);

        assertThat(member.toString())
                .isEqualTo(String.format(MEMBER_RESPONSE_TO_STRING_FORMAT, userId, Emails.mask(EMAIL),
                        MembershipStatus.ACTIVE, NOW, roles))
                .doesNotContain(EMAIL, FIRST_NAME, LAST_NAME, OTHER_NAMES);
    }
}
