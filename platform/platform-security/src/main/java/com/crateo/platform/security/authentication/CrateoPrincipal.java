package com.crateo.platform.security.authentication;

import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.FIELD_FIRST_NAME;
import static com.crateo.platform.contracts.Constants.FIELD_LAST_NAME;
import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;
import static com.crateo.platform.core.tenant.TenantConstants.FIELD_TENANT;
import static com.crateo.platform.security.SecurityConstants.FIELD_ACL;
import static com.crateo.platform.security.SecurityConstants.FIELD_AUTH_VERSION;
import static com.crateo.platform.security.SecurityConstants.MIN_ACL_ENTRIES;
import static com.crateo.platform.security.SecurityConstants.MIN_AUTH_VERSION;
import static com.crateo.platform.security.SecurityConstants.PRINCIPAL_TO_STRING_FORMAT;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The signed-in user, as the access token describes them (design doc §8), with their names and email from the
 * standard OIDC claims.
 *
 * @param userId      the user ({@code sub})
 * @param tenant      the business the token was issued for ({@code bid})
 * @param acl         the user's role per location ({@code acl}), keyed by location ID or {@code *} for every location
 * @param authVersion the authorization version the token was issued at ({@code av})
 * @param firstName   the user's first name ({@code given_name})
 * @param lastName    the user's last name ({@code family_name})
 * @param otherNames  the user's middle names ({@code middle_name}), if any
 * @param email       the user's normalised email ({@code email})
 */
public record CrateoPrincipal(
        @NotNull UUID userId,
        @NotNull TenantId tenant,
        @NotEmpty Map<@NotNull String, @NotNull Role> acl,
        @Min(MIN_AUTH_VERSION) long authVersion,
        @NotBlank String firstName,
        @NotBlank String lastName,
        @Nullable String otherNames,
        @NotBlank String email
) {

    /**
     * Checks every component and keeps an unmodifiable copy of {@code acl}. A record is built with {@code new}, so
     * the constraints are documentation and these checks enforce them.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a component is null, {@code acl} is empty,
     *                         {@code authVersion} is negative, or a name or the email is blank
     */
    public CrateoPrincipal {
        Guards.requireNonNull(userId, FIELD_USER_ID);
        Guards.requireNonNull(tenant, FIELD_TENANT);
        Guards.requireNonNull(acl, FIELD_ACL);
        Guards.requireAtLeast(acl.size(), MIN_ACL_ENTRIES, FIELD_ACL);
        Guards.requireAtLeast(authVersion, MIN_AUTH_VERSION, FIELD_AUTH_VERSION);
        Guards.requireNotBlank(firstName, FIELD_FIRST_NAME);
        Guards.requireNotBlank(lastName, FIELD_LAST_NAME);
        Guards.requireNotBlank(email, FIELD_EMAIL);
        acl = Map.copyOf(acl);
    }

    /**
     * Describes the principal by its IDs and access, without the names or email, so logging it leaks no personal data.
     *
     * @return the log-safe description
     */
    @Override
    public String toString() {
        return String.format(PRINCIPAL_TO_STRING_FORMAT, userId, tenant, acl, authVersion);
    }
}
