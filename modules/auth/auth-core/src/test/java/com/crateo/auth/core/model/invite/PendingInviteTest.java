package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.constant.invite.InviteConstants.PENDING_INVITE_TO_STRING_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.util.Emails;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code PendingInvite}'s {@code toString}, which masks the email.
 */
class PendingInviteTest {

    /**
     * Verifies {@code toString} shows the IDs and the masked email, never the address itself.
     */
    @Test
    void toStringMasksEmail() {
        UUID inviteId = Ids.newId();
        UUID businessId = Ids.newId();

        assertThat(new PendingInvite(inviteId, businessId, EMAIL).toString())
                .isEqualTo(String.format(PENDING_INVITE_TO_STRING_FORMAT, inviteId, businessId, Emails.mask(EMAIL)))
                .doesNotContain(EMAIL);
    }
}
