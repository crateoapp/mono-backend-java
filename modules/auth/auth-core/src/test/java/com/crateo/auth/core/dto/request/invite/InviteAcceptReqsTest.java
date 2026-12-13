package com.crateo.auth.core.dto.request.invite;

import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NEW_PASSWORD;
import static com.crateo.auth.core.constant.invite.InviteConstants.ACCEPT_INVITE_REQUEST_TO_STRING;
import static com.crateo.auth.core.constant.invite.InviteConstants.INSPECT_INVITE_REQUEST_TO_STRING;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for the {@code toString} of {@code InspectInviteReq} and {@code AcceptInviteReq}, which never show the
 * token or the password.
 */
class InviteAcceptReqsTest {

    private static final String TOKEN = "invite-token";

    /**
     * Verifies {@code InspectInviteReq.toString} hides the token.
     */
    @Test
    void inspectRequestHidesToken() {
        assertThat(new InspectInviteReq(TOKEN).toString())
                .isEqualTo(INSPECT_INVITE_REQUEST_TO_STRING)
                .doesNotContain(TOKEN);
    }

    /**
     * Verifies {@code AcceptInviteReq.toString} hides the token, the names and the password.
     */
    @Test
    void acceptRequestHidesTokenAndPassword() {
        assertThat(new AcceptInviteReq(TOKEN, FIRST_NAME, LAST_NAME, null, NEW_PASSWORD).toString())
                .isEqualTo(ACCEPT_INVITE_REQUEST_TO_STRING)
                .doesNotContain(TOKEN, FIRST_NAME, LAST_NAME, NEW_PASSWORD);
    }
}
