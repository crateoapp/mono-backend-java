package com.crateo.platform.security.authentication;

import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static com.crateo.platform.security.SecurityConstants.CLAIM_ACL;
import static com.crateo.platform.security.SecurityConstants.CLAIM_AUTH_VERSION;
import static com.crateo.platform.security.SecurityConstants.CLAIM_BUSINESS_ID;
import static com.crateo.platform.security.SecurityConstants.MSG_INVALID_CLAIMS;
import static com.crateo.platform.security.SecurityConstants.MSG_TOKEN_REVOKED;
import static com.crateo.platform.security.testsupport.SecurityFixtures.AUTH_VERSION;
import static com.crateo.platform.security.testsupport.SecurityFixtures.EMAIL;
import static com.crateo.platform.security.testsupport.SecurityFixtures.FIRST_NAME;
import static com.crateo.platform.security.testsupport.SecurityFixtures.LAST_NAME;
import static com.crateo.platform.security.testsupport.SecurityFixtures.LOCATION_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.OTHER_NAMES;
import static com.crateo.platform.security.testsupport.SecurityFixtures.TENANT;
import static com.crateo.platform.security.testsupport.SecurityFixtures.USER_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.jwt;
import static com.crateo.platform.security.testsupport.SecurityFixtures.validClaims;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.crateo.platform.contracts.security.Role;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

/**
 * Tests that the converter reads every Crateo claim into the principal, refuses each kind of missing or malformed
 * claim as a bad token (never a server error), and refuses a revoked token.
 */
class CrateoJwtConverterTest {

    private static final int NUMBER = 7;
    private static final double FRACTION = 1.5;
    private static final long NEGATIVE_VERSION = -1L;
    private static final String NOT_A_UUID = "ikeja";
    private static final String UNKNOWN_ROLE = "ADMIN";
    private static final String BLANK = " ";

    private AuthVersionCheck authVersionCheck;
    private CrateoJwtConverter crateoJwtConverter;

    /**
     * Creates the converter with a revocation check that accepts every token.
     */
    @BeforeEach
    void setUp() {
        authVersionCheck = mock(AuthVersionCheck.class);
        crateoJwtConverter = new CrateoJwtConverter(authVersionCheck);
    }

    /**
     * Verifies a valid token becomes an authenticated {@code CrateoAuthentication} with every claim read, after the
     * revocation check.
     */
    @Test
    void validTokenBecomesAuthentication() {
        Jwt jwt = jwt(validClaims());

        AbstractAuthenticationToken authentication = crateoJwtConverter.convert(jwt);

        assertThat(authentication).isInstanceOfSatisfying(CrateoAuthentication.class, crateo -> {
            assertThat(crateo.crateoPrincipal()).isEqualTo(new CrateoPrincipal(USER_ID, TENANT,
                    Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL));
            assertThat(crateo.getToken()).isSameAs(jwt);
        });
        verify(authVersionCheck).requireCurrent(any(CrateoPrincipal.class));
    }

    /**
     * Verifies a {@code middle_name} claim is read into {@code otherNames}.
     */
    @Test
    void middleNameIsRead() {
        Map<String, Object> claims = validClaims();
        claims.put(StandardClaimNames.MIDDLE_NAME, OTHER_NAMES);

        CrateoPrincipal principal = ((CrateoAuthentication) crateoJwtConverter.convert(jwt(claims))).crateoPrincipal();

        assertThat(principal.otherNames()).isEqualTo(OTHER_NAMES);
    }

    /**
     * Verifies location keys are stored in canonical (lowercase) form, several entries are kept, and an {@code av}
     * that JSON parsing turned into an {@code Integer} is read.
     */
    @Test
    void locationKeysAreCanonicalAndIntegerVersionIsRead() {
        Map<String, Object> claims = validClaims();
        claims.put(CLAIM_ACL, Map.of(LOCATION_ID.toString().toUpperCase(Locale.ROOT), Role.MANAGER.name(),
                ALL_LOCATIONS, Role.SALES.name()));
        claims.put(CLAIM_AUTH_VERSION, (int) AUTH_VERSION);

        CrateoPrincipal principal = ((CrateoAuthentication) crateoJwtConverter.convert(jwt(claims))).crateoPrincipal();

        assertThat(principal.acl())
                .containsExactlyInAnyOrderEntriesOf(Map.of(LOCATION_ID.toString(), Role.MANAGER,
                        ALL_LOCATIONS, Role.SALES));
        assertThat(principal.authVersion()).isEqualTo(AUTH_VERSION);
    }

    /**
     * Lists every way a claim can be missing or malformed.
     *
     * @return a description and the change that breaks the claims
     */
    static Stream<Arguments> malformedClaims() {
        return Stream.of(
                broken("no sub", claims -> claims.remove(JwtClaimNames.SUB)),
                broken("sub not text", claims -> claims.put(JwtClaimNames.SUB, NUMBER)),
                broken("sub not a UUID", claims -> claims.put(JwtClaimNames.SUB, NOT_A_UUID)),
                broken("no bid", claims -> claims.remove(CLAIM_BUSINESS_ID)),
                broken("bid not a UUID", claims -> claims.put(CLAIM_BUSINESS_ID, NOT_A_UUID)),
                broken("no acl", claims -> claims.remove(CLAIM_ACL)),
                broken("acl not an object", claims -> claims.put(CLAIM_ACL, Role.OWNER.name())),
                broken("acl empty", claims -> claims.put(CLAIM_ACL, Map.of())),
                broken("acl key not text", claims -> claims.put(CLAIM_ACL, Map.of(NUMBER, Role.OWNER.name()))),
                broken("acl key not a UUID", claims -> claims.put(CLAIM_ACL, Map.of(NOT_A_UUID, Role.OWNER.name()))),
                broken("acl role not text", claims -> claims.put(CLAIM_ACL, Map.of(ALL_LOCATIONS, NUMBER))),
                broken("acl role unknown", claims -> claims.put(CLAIM_ACL, Map.of(ALL_LOCATIONS, UNKNOWN_ROLE))),
                broken("acl role lowercase", claims -> claims.put(CLAIM_ACL,
                        Map.of(ALL_LOCATIONS, Role.OWNER.name().toLowerCase(Locale.ROOT)))),
                broken("no av", claims -> claims.remove(CLAIM_AUTH_VERSION)),
                broken("av a fraction", claims -> claims.put(CLAIM_AUTH_VERSION, FRACTION)),
                broken("av text", claims -> claims.put(CLAIM_AUTH_VERSION, String.valueOf(AUTH_VERSION))),
                broken("av negative", claims -> claims.put(CLAIM_AUTH_VERSION, NEGATIVE_VERSION)),
                broken("no given_name", claims -> claims.remove(StandardClaimNames.GIVEN_NAME)),
                broken("given_name not text", claims -> claims.put(StandardClaimNames.GIVEN_NAME, NUMBER)),
                broken("given_name blank", claims -> claims.put(StandardClaimNames.GIVEN_NAME, BLANK)),
                broken("no family_name", claims -> claims.remove(StandardClaimNames.FAMILY_NAME)),
                broken("middle_name not text", claims -> claims.put(StandardClaimNames.MIDDLE_NAME, NUMBER)),
                broken("no email", claims -> claims.remove(StandardClaimNames.EMAIL)));
    }

    /**
     * Verifies each missing or malformed claim is refused as a bad token, keeping the reason as the cause, and the
     * revocation check never runs.
     *
     * @param description what is wrong, for the test name
     * @param breakClaims the change that breaks the claims
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("malformedClaims")
    void malformedClaimIsBadToken(String description, Consumer<Map<String, Object>> breakClaims) {
        Map<String, Object> claims = validClaims();
        breakClaims.accept(claims);
        Jwt jwt = jwt(claims);

        assertThatThrownBy(() -> crateoJwtConverter.convert(jwt))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessage(MSG_INVALID_CLAIMS)
                .hasCauseInstanceOf(RuntimeException.class);
        verifyNoInteractions(authVersionCheck);
    }

    /**
     * Verifies a revoked token is refused with the revocation check's own exception.
     */
    @Test
    void revokedTokenIsRefused() {
        doThrow(new InvalidBearerTokenException(MSG_TOKEN_REVOKED))
                .when(authVersionCheck).requireCurrent(any(CrateoPrincipal.class));
        Jwt jwt = jwt(validClaims());

        assertThatThrownBy(() -> crateoJwtConverter.convert(jwt))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessage(MSG_TOKEN_REVOKED);
    }

    /**
     * Pairs a description with a change to the claims.
     *
     * @param description what is wrong
     * @param breakClaims the change
     * @return the test arguments
     */
    private static Arguments broken(String description, Consumer<Map<String, Object>> breakClaims) {
        return Arguments.of(description, breakClaims);
    }
}
