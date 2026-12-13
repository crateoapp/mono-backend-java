package com.crateo.auth.core.entity;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.invite.InviteConstants.FIELD_INVITED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code Invitation}: a new invite starts {@code PENDING}, created and updated at once, and its
 * constructor refuses missing parts.
 */
class InvitationTest {

    private static final String BLANK = " ";

    private final UUID id = Ids.newId();
    private final UUID invitedBy = Ids.newId();
    private final UUID businessId = Ids.newId();

    /**
     * Verifies a new invite keeps its IDs and email and starts {@code PENDING} at its creation time.
     */
    @Test
    void startsPending() {
        Invitation invitation = new Invitation(id, NOW, EMAIL, invitedBy, businessId);

        assertThat(invitation.getId()).isEqualTo(id);
        assertThat(invitation.getEmail()).isEqualTo(EMAIL);
        assertThat(invitation.getInvitedBy()).isEqualTo(invitedBy);
        assertThat(invitation.getBusinessId()).isEqualTo(businessId);
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.PENDING);
        assertThat(invitation.getCreatedAt()).isEqualTo(NOW);
        assertThat(invitation.getUpdatedAt()).isEqualTo(NOW);
        assertThat(invitation.getVersion()).isZero();
    }

    /**
     * Verifies every missing ID or time, and a blank email, is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesMissingParts() {
        assertValidationFailure(() -> new Invitation(null, NOW, EMAIL, invitedBy, businessId),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new Invitation(id, null, EMAIL, invitedBy, businessId),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertValidationFailure(() -> new Invitation(id, NOW, BLANK, invitedBy, businessId),
                String.format(MSG_BLANK, FIELD_EMAIL));
        assertValidationFailure(() -> new Invitation(id, NOW, EMAIL, null, businessId),
                String.format(MSG_REQUIRED, FIELD_INVITED_BY));
        assertValidationFailure(() -> new Invitation(id, NOW, EMAIL, invitedBy, null),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
    }
}
