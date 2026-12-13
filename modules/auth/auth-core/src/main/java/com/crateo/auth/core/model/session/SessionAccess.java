package com.crateo.auth.core.model.session;

import static com.crateo.auth.core.constant.user.UserConstants.FIELD_IDENTITY;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;
import static com.crateo.platform.security.SecurityConstants.FIELD_ACL;
import static com.crateo.platform.security.SecurityConstants.FIELD_AUTH_VERSION;
import static com.crateo.platform.security.SecurityConstants.MIN_ACL_ENTRIES;
import static com.crateo.platform.security.SecurityConstants.MIN_AUTH_VERSION;

import com.crateo.auth.core.model.user.UserIdentity;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;

/**
 * What an access token says: who the user is, which business, the role per location ({@code acl}), the
 * authorization version ({@code av}), and the user's names and email. The same claims {@code CrateoJwtConverter}
 * reads back.
 *
 * @param userId      the user ({@code sub})
 * @param tenantId    the business ({@code bid})
 * @param acl         the role per location: {@code "*"} for every location, otherwise the location ID
 * @param authVersion the user's authorization version ({@code av})
 * @param identity    the user's names and email ({@code given_name}, {@code family_name}, {@code middle_name},
 *                    {@code email})
 */
public record SessionAccess(
        @NotNull UUID userId,
        @NotNull TenantId tenantId,
        @NotEmpty Map<@NotNull String, @NotNull Role> acl,
        @Min(MIN_AUTH_VERSION) long authVersion,
        @NotNull @Valid UserIdentity identity
) {

    /**
     * Checks every component and keeps an unmodifiable copy of {@code acl}. Bean Validation doesn't run when a record
     * is built, so these checks make sure no invalid {@code SessionAccess} exists.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a
     *                                                             component is null, {@code acl} is empty, or
     *                                                             {@code authVersion} is negative
     */
    public SessionAccess {
        Guards.requireNonNull(userId, FIELD_USER_ID);
        Guards.requireNonNull(tenantId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(acl, FIELD_ACL);
        Guards.requireAtLeast(acl.size(), MIN_ACL_ENTRIES, FIELD_ACL);
        Guards.requireAtLeast(authVersion, MIN_AUTH_VERSION, FIELD_AUTH_VERSION);
        Guards.requireNonNull(identity, FIELD_IDENTITY);
        acl = Map.copyOf(acl);
    }
}
