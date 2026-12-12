package com.crateo.platform.security.testsupport;

import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static com.crateo.platform.security.SecurityConstants.CLAIM_ACL;
import static com.crateo.platform.security.SecurityConstants.CLAIM_AUTH_VERSION;
import static com.crateo.platform.security.SecurityConstants.CLAIM_BUSINESS_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.security.authentication.CrateoAuthentication;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;

/**
 * Shared values and builders for {@code platform-security}'s unit tests.
 */
public final class SecurityFixtures {

    public static final UUID USER_ID = UUID.fromString("0190a1b2-0000-7000-8000-000000000001");
    public static final UUID BUSINESS_ID = UUID.fromString("0190a1b2-0000-7000-8000-000000000002");
    public static final UUID LOCATION_ID = UUID.fromString("0190a1b2-0000-7000-8000-00000000000a");
    public static final TenantId TENANT = TenantId.of(BUSINESS_ID);
    public static final Map<String, Role> OWNER_EVERYWHERE = Map.of(ALL_LOCATIONS, Role.OWNER);
    public static final long AUTH_VERSION = 3L;
    public static final String FIRST_NAME = "Ada";
    public static final String LAST_NAME = "Okafor";
    public static final String OTHER_NAMES = "Chiamaka";
    public static final String EMAIL = "ada@example.com";
    public static final String TOKEN_VALUE = "token";
    public static final String ALG_HEADER = "alg";
    public static final String RS256 = "RS256";

    /**
     * Not instantiable.
     */
    private SecurityFixtures() {
    }

    /**
     * Returns a valid principal: owner everywhere, at {@code AUTH_VERSION}, with no other names.
     *
     * @return the principal
     */
    public static CrateoPrincipal principal() {
        return principal(OWNER_EVERYWHERE);
    }

    /**
     * Returns a valid principal holding the roles in {@code acl}, at {@code AUTH_VERSION}, with no other names.
     *
     * @param acl the role per location key ({@code *} or a location ID)
     * @return the principal
     */
    public static CrateoPrincipal principal(Map<String, Role> acl) {
        return new CrateoPrincipal(USER_ID, TENANT, acl, AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL);
    }

    /**
     * Returns the claims of a valid token for {@code principal()}, as Spring's decoder produces them.
     *
     * @return a mutable copy of the claims, to adjust per test
     */
    public static Map<String, Object> validClaims() {
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaimNames.SUB, USER_ID.toString());
        claims.put(CLAIM_BUSINESS_ID, BUSINESS_ID.toString());
        claims.put(CLAIM_ACL, Map.of(ALL_LOCATIONS, Role.OWNER.name()));
        claims.put(CLAIM_AUTH_VERSION, AUTH_VERSION);
        claims.put(StandardClaimNames.GIVEN_NAME, FIRST_NAME);
        claims.put(StandardClaimNames.FAMILY_NAME, LAST_NAME);
        claims.put(StandardClaimNames.EMAIL, EMAIL);
        return claims;
    }

    /**
     * Builds a decoded token with {@code claims}.
     *
     * @param claims the claims
     * @return the token
     */
    public static Jwt jwt(Map<String, Object> claims) {
        return Jwt.withTokenValue(TOKEN_VALUE).header(ALG_HEADER, RS256).claims(all -> all.putAll(claims)).build();
    }

    /**
     * Returns an authenticated {@code CrateoAuthentication} for {@code principal()}.
     *
     * @return the authentication
     */
    public static CrateoAuthentication authentication() {
        return new CrateoAuthentication(jwt(validClaims()), principal());
    }

    /**
     * Returns an authenticated {@code CrateoAuthentication} for a user holding the roles in {@code acl}.
     *
     * @param acl the role per location key ({@code *} or a location ID)
     * @return the authentication
     */
    public static CrateoAuthentication authentication(Map<String, Role> acl) {
        return new CrateoAuthentication(jwt(validClaims()), principal(acl));
    }

    /**
     * Asserts that {@code call} fails with {@code COMMON_VALIDATION_FAILED}.
     *
     * @param call the call
     */
    public static void expectValidationFailure(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(CrateoException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED));
    }
}
