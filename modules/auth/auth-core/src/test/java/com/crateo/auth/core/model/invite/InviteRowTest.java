package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.constant.invite.InviteConstants.INVITE_ROW_TO_STRING_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.util.Emails;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code InviteRow}: reading the stored status back, and a {@code toString} with the email masked and
 * the inviter's names left out.
 */
class InviteRowTest {

    private final UUID inviteId = Ids.newId();
    private final UUID invitedBy = Ids.newId();
    private final InviteRow row = new InviteRow(inviteId, EMAIL, InvitationStatus.REPLACED.name(), invitedBy,
            FIRST_NAME, LAST_NAME, NOW);

    /**
     * Verifies {@code status} reads the stored name back as the {@code InvitationStatus}.
     */
    @Test
    void statusReadsStoredName() {
        assertThat(row.status()).isEqualTo(InvitationStatus.REPLACED);
    }

    /**
     * Verifies {@code toString} shows the IDs, masked email, status and send time, never the address or names.
     */
    @Test
    void toStringMasksEmailAndLeavesOutNames() {
        assertThat(row.toString())
                .isEqualTo(String.format(INVITE_ROW_TO_STRING_FORMAT, inviteId, Emails.mask(EMAIL),
                        InvitationStatus.REPLACED.name(), invitedBy, NOW))
                .doesNotContain(EMAIL, FIRST_NAME, LAST_NAME);
    }
}
