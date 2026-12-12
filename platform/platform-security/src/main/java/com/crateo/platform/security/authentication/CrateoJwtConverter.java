package com.crateo.platform.security.authentication;

import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static com.crateo.platform.security.SecurityConstants.CLAIM_ACL;
import static com.crateo.platform.security.SecurityConstants.CLAIM_AUTH_VERSION;
import static com.crateo.platform.security.SecurityConstants.CLAIM_BUSINESS_ID;
import static com.crateo.platform.security.SecurityConstants.MSG_INVALID_CLAIMS;
import static com.crateo.platform.security.SecurityConstants.MSG_MALFORMED_CLAIM;
import static com.crateo.platform.security.SecurityConstants.MSG_MISSING_CLAIM;

import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

/**
 * Turns an access token whose signature, issuer, audience and lifetime have already been checked into a
 * {@code CrateoAuthentication}: reads {@code sub}, {@code bid}, {@code acl}, {@code av} and the user's names and email,
 * then refuses the token if AuthModule has revoked it. A missing or malformed claim is a bad token ({@code 401}),
 * never a server error.
 *
 * <p>A class, not a record: it is a service, and a record would expose its {@code AuthVersionCheck} through an accessor
 * and give it meaningless {@code equals} and {@code toString}. Registered only in a servlet web application, like
 * {@code SecurityConfiguration}, which uses it.
 */
@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class CrateoJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final Logger log = LoggerFactory.getLogger(CrateoJwtConverter.class);

    private final AuthVersionCheck authVersionCheck;

    /**
     * Creates the converter.
     *
     * @param authVersionCheck the immediate-revocation check
     */
    public CrateoJwtConverter(AuthVersionCheck authVersionCheck) {
        this.authVersionCheck = authVersionCheck;
    }

    /**
     * Reads the principal from {@code jwt}, refuses a revoked token, and returns the authentication.
     *
     * @param jwt the checked access token
     * @return the authenticated {@code CrateoAuthentication}
     * @throws InvalidBearerTokenException when a claim is missing or malformed, or the token was revoked
     */
    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        CrateoPrincipal principal = principalOf(jwt);
        authVersionCheck.requireCurrent(principal);
        return new CrateoAuthentication(jwt, principal);
    }

    /**
     * Builds the principal from the token's claims. A missing or malformed claim is logged as a warning: the token
     * passed its signature check, so broken claims point at how tokens are issued. The log names the claim problem,
     * never the token.
     *
     * @param jwt the access token
     * @return the principal
     * @throws InvalidBearerTokenException when a claim is missing or malformed, with the reason as its cause
     */
    private static CrateoPrincipal principalOf(Jwt jwt) {
        try {
            return new CrateoPrincipal(uuidClaim(jwt, JwtClaimNames.SUB),
                    TenantId.of(uuidClaim(jwt, CLAIM_BUSINESS_ID)), acl(jwt), authVersion(jwt),
                    stringClaim(jwt, StandardClaimNames.GIVEN_NAME), stringClaim(jwt, StandardClaimNames.FAMILY_NAME),
                    optionalStringClaim(jwt, StandardClaimNames.MIDDLE_NAME),
                    stringClaim(jwt, StandardClaimNames.EMAIL));
        } catch (IllegalArgumentException | CrateoException e) {
            log.atWarn().setMessage("Rejected a signed token with invalid claims: {}").addArgument(e::getMessage).log();
            throw new InvalidBearerTokenException(MSG_INVALID_CLAIMS, e);
        }
    }

    /**
     * Returns claim {@code name}, which must be present.
     *
     * @param jwt  the access token
     * @param name the claim name
     * @return the claim's value
     * @throws IllegalArgumentException when the claim is absent or null
     */
    private static Object requireClaim(Jwt jwt, String name) {
        Object value = jwt.getClaims().get(name);
        if (Objects.isNull(value)) {
            throw new IllegalArgumentException(String.format(MSG_MISSING_CLAIM, name));
        }
        return value;
    }

    /**
     * Reads claim {@code name} as text, which must be present.
     *
     * @param jwt  the access token
     * @param name the claim name
     * @return the text
     * @throws IllegalArgumentException when the claim is absent or not text
     */
    private static String stringClaim(Jwt jwt, String name) {
        if (requireClaim(jwt, name) instanceof String text) {
            return text;
        }
        throw new IllegalArgumentException(String.format(MSG_MALFORMED_CLAIM, name));
    }

    /**
     * Reads claim {@code name} as text, or {@code null} when the token leaves it out.
     *
     * @param jwt  the access token
     * @param name the claim name
     * @return the text, or {@code null}
     * @throws IllegalArgumentException when the claim is present but not text
     */
    private static @Nullable String optionalStringClaim(Jwt jwt, String name) {
        return switch (jwt.getClaims().get(name)) {
            case null -> null;
            case String text -> text;
            default -> throw new IllegalArgumentException(String.format(MSG_MALFORMED_CLAIM, name));
        };
    }

    /**
     * Reads claim {@code name} as a UUID.
     *
     * @param jwt  the access token
     * @param name the claim name
     * @return the UUID
     * @throws IllegalArgumentException when the claim is absent, not text, or not a UUID
     */
    private static UUID uuidClaim(Jwt jwt, String name) {
        if (requireClaim(jwt, name) instanceof String text) {
            return UUID.fromString(text);
        }
        throw new IllegalArgumentException(String.format(MSG_MALFORMED_CLAIM, name));
    }

    /**
     * Reads the {@code acl} claim: an object mapping a location ID, or {@code *}, to a role name.
     *
     * @param jwt the access token
     * @return the role per location, keyed by the location ID in canonical form or {@code *}
     * @throws IllegalArgumentException when the claim is absent, not an object, or has a bad key or role
     */
    private static Map<String, Role> acl(Jwt jwt) {
        if (!(requireClaim(jwt, CLAIM_ACL) instanceof Map<?, ?> claim)) {
            throw new IllegalArgumentException(String.format(MSG_MALFORMED_CLAIM, CLAIM_ACL));
        }
        Map<String, Role> acl = HashMap.newHashMap(claim.size());
        claim.forEach((location, role) -> acl.put(locationKey(location), role(role)));
        return acl;
    }

    /**
     * Reads one {@code acl} key: {@code *}, or a location ID returned in canonical form.
     *
     * @param location the key
     * @return {@code *} or the canonical location ID
     * @throws IllegalArgumentException when the key is not {@code *} and not a UUID
     */
    private static String locationKey(Object location) {
        if (ALL_LOCATIONS.equals(location)) {
            return ALL_LOCATIONS;
        }
        if (location instanceof String text) {
            return UUID.fromString(text).toString();
        }
        throw new IllegalArgumentException(String.format(MSG_MALFORMED_CLAIM, CLAIM_ACL));
    }

    /**
     * Reads one {@code acl} value as a role.
     *
     * @param role the value
     * @return the role
     * @throws IllegalArgumentException when the value is not the name of a role
     */
    private static Role role(Object role) {
        if (role instanceof String name) {
            return Role.valueOf(name);
        }
        throw new IllegalArgumentException(String.format(MSG_MALFORMED_CLAIM, CLAIM_ACL));
    }

    /**
     * Reads the {@code av} claim, a whole number.
     *
     * @param jwt the access token
     * @return the authorization version
     * @throws IllegalArgumentException when the claim is absent or not a whole number
     */
    private static long authVersion(Jwt jwt) {
        return switch (requireClaim(jwt, CLAIM_AUTH_VERSION)) {
            case Long version -> version;
            case Integer version -> version;
            default -> throw new IllegalArgumentException(String.format(MSG_MALFORMED_CLAIM, CLAIM_AUTH_VERSION));
        };
    }
}
