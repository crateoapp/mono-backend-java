package com.crateo.auth.core.dto.response.invite;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.constant.invite.InviteConstants.INVITER_RESPONSE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.invite.InviteConstants.INVITE_SUMMARY_RESPONSE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.user.UserConstants.ALL_LOCATIONS_ID;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.dto.response.role.RoleRes;
import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.model.invite.InviteRoleRow;
import com.crateo.auth.core.model.invite.InviteRow;
import com.crateo.auth.core.model.invite.ListedInvite;
import com.crateo.auth.core.util.Emails;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code InviteSummaryRes} and its {@code InviterRes}: mapping from a listed invite, and a
 * {@code toString} with the email masked and the names left out.
 */
class InviteSummaryResTest {

    private final UUID userId = Ids.newId();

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
     * Verifies {@code InviteSummaryRes} and its {@code InviterRes} print the masked email and no names.
     */
    @Test
    void inviteToStringMasksEmail() {
        UUID inviteId = Ids.newId();
        InviterRes inviter = new InviterRes(userId, FIRST_NAME, LAST_NAME);
        List<RoleRes> roles = List.of(new RoleRes(Ids.newId(), Role.SALES));
        InviteSummaryRes invite = new InviteSummaryRes(inviteId, EMAIL, InvitationStatus.PENDING, inviter, NOW, roles);

        assertThat(inviter.toString()).hasToString(String.format(INVITER_RESPONSE_TO_STRING_FORMAT, userId));
        assertThat(invite.toString())
                .isEqualTo(String.format(INVITE_SUMMARY_RESPONSE_TO_STRING_FORMAT, inviteId, Emails.mask(EMAIL),
                        InvitationStatus.PENDING, inviter, NOW, roles))
                .doesNotContain(EMAIL, FIRST_NAME, LAST_NAME);
    }
}
