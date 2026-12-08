package com.crateo.platform.security.actor;

import static com.crateo.platform.security.testsupport.SecurityFixtures.USER_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.authentication;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Tests that the current actor is the user of the authenticated access token, and nobody otherwise.
 */
class SecurityCurrentActorTest {

    private static final String OTHER_USER = "someone";
    private static final String NO_CREDENTIALS = "";

    private final SecurityCurrentActor actor = new SecurityCurrentActor();

    /**
     * Clears the security context, so no test sees another's user.
     */
    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    /**
     * Verifies the actor is the token's user.
     */
    @Test
    void actorIsTokenUser() {
        SecurityContextHolder.getContext().setAuthentication(authentication());

        assertThat(actor.userId()).contains(USER_ID);
    }

    /**
     * Verifies there is no actor when nothing is authenticated, as in Kafka consumers and scheduled jobs.
     */
    @Test
    void noActorWithoutAuthentication() {
        assertThat(actor.userId()).isEmpty();
    }

    /**
     * Verifies there is no actor for any other kind of authentication.
     */
    @Test
    void noActorForOtherAuthentication() {
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken(OTHER_USER, NO_CREDENTIALS));

        assertThat(actor.userId()).isEmpty();
    }
}
