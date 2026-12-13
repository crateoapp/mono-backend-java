package com.crateo.auth.core.entity;

import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.invite.InviteConstants.FIELD_INVITATION_ID;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.security.SecurityConstants.FIELD_ROLE;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code InvitationRole}: it keeps its parts, reads the role back from its stored name, and its
 * constructor refuses missing parts.
 */
class InvitationRoleTest {

    private final UUID id = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID locationId = Ids.newId();
    private final UUID invitationId = Ids.newId();

    /**
     * Verifies a new role keeps its IDs and reads its role back.
     */
    @Test
    void keepsParts() {
        InvitationRole invitationRole = new InvitationRole(id, Role.MANAGER, businessId, locationId, invitationId);

        assertThat(invitationRole.getId()).isEqualTo(id);
        assertThat(invitationRole.getRole()).isEqualTo(Role.MANAGER);
        assertThat(invitationRole.getBusinessId()).isEqualTo(businessId);
        assertThat(invitationRole.getLocationId()).isEqualTo(locationId);
        assertThat(invitationRole.getInvitationId()).isEqualTo(invitationId);
    }

    /**
     * Verifies every missing part is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesMissingParts() {
        assertValidationFailure(() -> new InvitationRole(null, Role.MANAGER, businessId, locationId, invitationId),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new InvitationRole(id, null, businessId, locationId, invitationId),
                String.format(MSG_REQUIRED, FIELD_ROLE));
        assertValidationFailure(() -> new InvitationRole(id, Role.MANAGER, null, locationId, invitationId),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new InvitationRole(id, Role.MANAGER, businessId, null, invitationId),
                String.format(MSG_REQUIRED, FIELD_LOCATION_ID));
        assertValidationFailure(() -> new InvitationRole(id, Role.MANAGER, businessId, locationId, null),
                String.format(MSG_REQUIRED, FIELD_INVITATION_ID));
    }
}
