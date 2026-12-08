package com.crateo.platform.security.authentication;

import static com.crateo.platform.security.SecurityConstants.FIELD_ACL;
import static com.crateo.platform.security.SecurityConstants.FIELD_AUTH_VERSION;
import static com.crateo.platform.security.SecurityConstants.FIELD_TENANT;
import static com.crateo.platform.security.SecurityConstants.FIELD_USER_ID;
import static com.crateo.platform.security.SecurityConstants.MIN_ACL_ENTRIES;
import static com.crateo.platform.security.SecurityConstants.MIN_AUTH_VERSION;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;

/**
 * The signed-in user, as the access token describes them (design doc §8).
 *
 * @param userId      the user ({@code sub})
 * @param tenant      the business the token was issued for ({@code bid})
 * @param acl         the user's role per location ({@code acl}), keyed by location ID or {@code *} for every location
 * @param authVersion the authorization version the token was issued at ({@code av})
 */
public record CrateoPrincipal(
        @NotNull UUID userId,
        @NotNull TenantId tenant,
        @NotEmpty Map<@NotNull String, @NotNull Role> acl,
        @Min(MIN_AUTH_VERSION) long authVersion
) {

    /**
     * Checks every component and keeps an unmodifiable copy of {@code acl}. A record is built with {@code new}, so
     * the constraints are documentation and these checks enforce them.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a component is null, {@code acl} is empty or
     *                         {@code authVersion} is negative
     */
    public CrateoPrincipal {
        Guards.requireNonNull(userId, FIELD_USER_ID);
        Guards.requireNonNull(tenant, FIELD_TENANT);
        Guards.requireNonNull(acl, FIELD_ACL);
        Guards.requireAtLeast(acl.size(), MIN_ACL_ENTRIES, FIELD_ACL);
        Guards.requireAtLeast(authVersion, MIN_AUTH_VERSION, FIELD_AUTH_VERSION);
        acl = Map.copyOf(acl);
    }
}
