package com.crateo.platform.security.authentication;

import static com.crateo.platform.security.SecurityConstants.FIELD_JWT;
import static com.crateo.platform.security.SecurityConstants.FIELD_PRINCIPAL;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.AbstractOAuth2TokenAuthenticationToken;

/**
 * A request authenticated by a valid, unrevoked access token. Carries no granted authorities: what the user may do
 * comes from the principal's {@code acl}, checked through the shared permission vocabulary.
 */
public class CrateoAuthentication extends AbstractOAuth2TokenAuthenticationToken<Jwt> {

    /**
     * Creates an authenticated token for {@code principal}, read from {@code jwt}.
     *
     * @param jwt       the checked access token
     * @param principal the user it describes
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code jwt} or {@code principal} is null
     */
    public CrateoAuthentication(@NotNull Jwt jwt, @NotNull CrateoPrincipal principal) {
        super(requireJwt(jwt), requirePrincipal(principal), jwt, List.of());
        setAuthenticated(true);
    }

    /**
     * Returns the user signed in on the current request, from the {@code SecurityContextHolder}.
     *
     * @return the principal, or empty when the request was not authenticated by an access token (a public path, a
     *         Kafka consumer, a scheduled job)
     */
    public static Optional<CrateoPrincipal> currentPrincipal() {
        return SecurityContextHolder.getContext().getAuthentication() instanceof CrateoAuthentication authentication
                ? Optional.of(authentication.crateoPrincipal())
                : Optional.empty();
    }

    /**
     * Returns the signed-in user.
     *
     * @return the principal
     */
    public CrateoPrincipal crateoPrincipal() {
        return (CrateoPrincipal) getPrincipal();
    }

    /**
     * Returns the user ID, so logs and Spring's {@code Principal} name a user without personal data.
     *
     * @return the {@code userId} as text
     */
    @Override
    public String getName() {
        return crateoPrincipal().userId().toString();
    }

    @Override
    public Map<String, Object> getTokenAttributes() {
        return getToken().getClaims();
    }

    /**
     * Checks {@code jwt} before the superclass stores it.
     *
     * @param jwt the access token
     * @return {@code jwt}
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code jwt} is null
     */
    private static Jwt requireJwt(Jwt jwt) {
        Guards.requireNonNull(jwt, FIELD_JWT);
        return jwt;
    }

    /**
     * Checks {@code principal} before the superclass stores it.
     *
     * @param principal the user
     * @return {@code principal}
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code principal} is null
     */
    private static CrateoPrincipal requirePrincipal(CrateoPrincipal principal) {
        Guards.requireNonNull(principal, FIELD_PRINCIPAL);
        return principal;
    }
}
