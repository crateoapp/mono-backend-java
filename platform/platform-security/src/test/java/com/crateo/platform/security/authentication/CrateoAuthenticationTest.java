package com.crateo.platform.security.authentication;

import static com.crateo.platform.security.testsupport.SecurityFixtures.TOKEN_VALUE;
import static com.crateo.platform.security.testsupport.SecurityFixtures.USER_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.authentication;
import static com.crateo.platform.security.testsupport.SecurityFixtures.expectValidationFailure;
import static com.crateo.platform.security.testsupport.SecurityFixtures.jwt;
import static com.crateo.platform.security.testsupport.SecurityFixtures.principal;
import static com.crateo.platform.security.testsupport.SecurityFixtures.validClaims;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Tests that {@code CrateoAuthentication} is authenticated, carries the principal and token, names the user by ID
 * only, and finds the signed-in user of the current request.
 */
class CrateoAuthenticationTest {

    private static final String OTHER_USER = "someone";
    private static final String NO_CREDENTIALS = "";

    /**
     * Verifies the token is authenticated, has no granted authorities, and exposes the principal, the token, its
     * claims and the user ID as its name.
     */
    @Test
    void carriesPrincipalAndToken() {
        Jwt jwt = jwt(validClaims());
        CrateoPrincipal principal = principal();

        CrateoAuthentication authentication = new CrateoAuthentication(jwt, principal);

        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getAuthorities()).isEmpty();
        assertThat(authentication.crateoPrincipal()).isSameAs(principal);
        assertThat(authentication.getPrincipal()).isSameAs(principal);
        assertThat(authentication.getToken()).isSameAs(jwt);
        assertThat(authentication.getCredentials()).isSameAs(jwt);
        assertThat(authentication.getTokenAttributes()).isEqualTo(jwt.getClaims());
        assertThat(authentication.getName()).isEqualTo(USER_ID.toString());
        assertThat(authentication.getToken().getTokenValue()).isEqualTo(TOKEN_VALUE);
    }

    /**
     * Verifies a null token or principal is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void nullArgumentsAreRefused() {
        Jwt jwt = jwt(validClaims());
        CrateoPrincipal principal = principal();

        expectValidationFailure(() -> new CrateoAuthentication(null, principal));
        expectValidationFailure(() -> new CrateoAuthentication(jwt, null));
    }

    /**
     * Verifies the current principal is the one of the request's access token.
     */
    @Test
    void currentPrincipalIsTokenUser() {
        CrateoAuthentication authentication = authentication();
        SecurityContextHolder.getContext().setAuthentication(authentication);

        assertThat(CrateoAuthentication.currentPrincipal()).containsSame(authentication.crateoPrincipal());
    }

    /**
     * Verifies there is no current principal when nothing is authenticated, or something other than an access token
     * is.
     */
    @Test
    void noCurrentPrincipalWithoutAccessToken() {
        assertThat(CrateoAuthentication.currentPrincipal()).isEmpty();

        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken(OTHER_USER, NO_CREDENTIALS));

        assertThat(CrateoAuthentication.currentPrincipal()).isEmpty();
    }

    /**
     * Clears the security context, so no test sees another's user.
     */
    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }
}
