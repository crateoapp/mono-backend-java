package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.appUser;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.invite.InviteConstants.FIELD_INVITE;
import static com.crateo.auth.core.constant.invite.InviteConstants.INVITE_ACCEPTANCE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.security.RateLimitConstants.FIELD_CLIENT_IP;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.model.user.AppUserModel;
import com.crateo.platform.contracts.id.Ids;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code InviteAcceptance}: the checks its constructor makes, {@code withUser}, and the
 * {@code toString} without the client IP.
 */
class InviteAcceptanceTest {

    private static final String BLANK = " ";

    private final PendingInvite invite = new PendingInvite(Ids.newId(), Ids.newId(), EMAIL);
    private final AccountSetup accountSetup = new AccountSetup(identity(), PASSWORD_HASH);

    /**
     * Verifies a blank client IP or a missing invite is refused, while the user and account setup may be absent.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesMissingParts() {
        assertValidationFailure(() -> new InviteAcceptance(BLANK, invite, null, null),
                String.format(MSG_BLANK, FIELD_CLIENT_IP));
        assertValidationFailure(() -> new InviteAcceptance(CLIENT_IP, null, null, null),
                String.format(MSG_REQUIRED, FIELD_INVITE));
        assertThat(new InviteAcceptance(CLIENT_IP, invite, null, null).user()).isNull();
    }

    /**
     * Verifies {@code withUser} sets the user and keeps every other part.
     */
    @Test
    void withUserKeepsOtherParts() {
        AppUserModel found = appUser(Ids.newId(), NOW);

        InviteAcceptance retry = new InviteAcceptance(CLIENT_IP, invite, null, accountSetup).withUser(found);

        assertThat(retry).isEqualTo(new InviteAcceptance(CLIENT_IP, invite, found, accountSetup));
    }

    /**
     * Verifies {@code toString} shows the parts' own log-safe descriptions and leaves out the client IP.
     */
    @Test
    void toStringLeavesOutIp() {
        AppUserModel user = appUser(Ids.newId(), null);
        InviteAcceptance acceptance = new InviteAcceptance(CLIENT_IP, invite, user, accountSetup);

        assertThat(acceptance.toString())
                .isEqualTo(String.format(INVITE_ACCEPTANCE_TO_STRING_FORMAT, invite, user, accountSetup))
                .doesNotContain(CLIENT_IP, EMAIL, PASSWORD_HASH);
    }
}
