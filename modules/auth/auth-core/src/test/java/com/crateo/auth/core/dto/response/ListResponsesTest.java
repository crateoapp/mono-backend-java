package com.crateo.auth.core.dto.response;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.OTHER_NAMES;
import static com.crateo.auth.core.constant.InviteConstants.INVITER_RESPONSE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.InviteConstants.INVITE_SUMMARY_RESPONSE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.MemberConstants.MEMBER_RESPONSE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.UserConstants.ALL_LOCATIONS_ID;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.HeldRole;
import com.crateo.auth.core.model.InviteRoleRow;
import com.crateo.auth.core.model.InviteRow;
import com.crateo.auth.core.model.ListedInvite;
import com.crateo.auth.core.model.ListedMember;
import com.crateo.auth.core.model.MemberRow;
import com.crateo.auth.core.util.Emails;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the list responses {@code RoleRes}, {@code MemberRes}, {@code InviteSummaryRes} and
 * {@code InviterRes}: mapping from the listed rows, and a {@code toString} with the email masked and names left out.
 */
class ListResponsesTest {

    private final UUID userId = Ids.newId();
    private final UUID locationId = Ids.newId();

    /**
     * Verifies {@code RoleRes.of} shows the all-locations ID as no location and keeps any other location.
     */
    @Test
    void roleShowsAllLocationsAsNull() {
        assertThat(RoleRes.of(ALL_LOCATIONS_ID, Role.OWNER)).isEqualTo(new RoleRes(null, Role.OWNER));
        assertThat(RoleRes.of(locationId, Role.SALES)).isEqualTo(new RoleRes(locationId, Role.SALES));
    }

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
     * Verifies {@code InviteSummaryRes.from} copies the invite, its inviter and its roles.
     */
    @Test
    void inviteMapsListedInvite() {
        UUID inviteId = Ids.newId();
        InviteRow row = new InviteRow(inviteId, EMAIL, InvitationStatus.PENDING.name(), userId, FIRST_NAME,
                LAST_NAME, NOW);
        ListedInvite listed = new ListedInvite(row, List.of(new InviteRoleRow(inviteId, ALL_LOCATIONS_ID,
                Role.ACCOUNTANT.name())));

        assertThat(InviteSummaryRes.from(listed)).isEqualTo(new InviteSummaryRes(inviteId, EMAIL,
                InvitationStatus.PENDING, new InviterRes(userId, FIRST_NAME, LAST_NAME), NOW,
                List.of(new RoleRes(null, Role.ACCOUNTANT))));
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

    /**
     * Verifies {@code InviteSummaryRes} and its {@code InviterRes} print the masked email and no names.
     */
    @Test
    void inviteToStringMasksEmail() {
        UUID inviteId = Ids.newId();
        InviterRes inviter = new InviterRes(userId, FIRST_NAME, LAST_NAME);
        List<RoleRes> roles = List.of(new RoleRes(locationId, Role.SALES));
        InviteSummaryRes invite = new InviteSummaryRes(inviteId, EMAIL, InvitationStatus.PENDING, inviter, NOW, roles);

        assertThat(inviter.toString()).isEqualTo(String.format(INVITER_RESPONSE_TO_STRING_FORMAT, userId));
        assertThat(invite.toString())
                .isEqualTo(String.format(INVITE_SUMMARY_RESPONSE_TO_STRING_FORMAT, inviteId, Emails.mask(EMAIL),
                        InvitationStatus.PENDING, inviter, NOW, roles))
                .doesNotContain(EMAIL, FIRST_NAME, LAST_NAME);
    }
}
