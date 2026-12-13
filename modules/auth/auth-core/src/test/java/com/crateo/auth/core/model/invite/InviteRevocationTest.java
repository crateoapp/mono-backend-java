package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.invite.InviteConstants.FIELD_REVOKED_BY;
import static com.crateo.auth.core.constant.invite.InviteConstants.INVITE_REVOCATION_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.security.RateLimitConstants.FIELD_CLIENT_IP;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_INVITE_ID;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code InviteRevocation}: the checks its constructor makes and the {@code toString} without the
 * client IP.
 */
class InviteRevocationTest {

    private static final String BLANK = " ";

    private final UUID inviteId = Ids.newId();
    private final UUID revokedBy = Ids.newId();
    private final UUID businessId = Ids.newId();

    /**
     * Verifies a missing invite, revoker or business, or a blank client IP, is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesMissingParts() {
        assertValidationFailure(() -> new InviteRevocation(null, revokedBy, businessId, CLIENT_IP),
                String.format(MSG_REQUIRED, FIELD_INVITE_ID));
        assertValidationFailure(() -> new InviteRevocation(inviteId, null, businessId, CLIENT_IP),
                String.format(MSG_REQUIRED, FIELD_REVOKED_BY));
        assertValidationFailure(() -> new InviteRevocation(inviteId, revokedBy, null, CLIENT_IP),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new InviteRevocation(inviteId, revokedBy, businessId, BLANK),
                String.format(MSG_BLANK, FIELD_CLIENT_IP));
    }

    /**
     * Verifies {@code toString} shows the IDs and leaves out the client IP.
     */
    @Test
    void toStringLeavesOutIp() {
        InviteRevocation revocation = new InviteRevocation(inviteId, revokedBy, businessId, CLIENT_IP);

        assertThat(revocation.toString())
                .isEqualTo(String.format(INVITE_REVOCATION_TO_STRING_FORMAT, inviteId, revokedBy, businessId))
                .doesNotContain(CLIENT_IP);
    }
}
