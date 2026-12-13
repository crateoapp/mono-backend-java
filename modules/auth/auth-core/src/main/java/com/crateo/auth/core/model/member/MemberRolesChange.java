package com.crateo.auth.core.model.member;

import static com.crateo.auth.core.constant.member.MemberConstants.FIELD_CHANGED_BY;
import static com.crateo.auth.core.constant.member.MemberConstants.MEMBER_ROLES_CHANGE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.role.RoleConstants.FIELD_ROLES;
import static com.crateo.auth.core.constant.role.RoleConstants.MAX_ROLE_ENTRIES;
import static com.crateo.auth.core.constant.role.RoleConstants.MIN_ROLE_ENTRIES;
import static com.crateo.auth.core.constant.security.RateLimitConstants.FIELD_CLIENT_IP;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;

import com.crateo.auth.core.dto.request.role.RoleReq;
import com.crateo.platform.contracts.Guards;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * A request to replace the roles a member holds in a business.
 *
 * @param userId     the member
 * @param roles      the new roles; kept as an unmodifiable copy
 * @param changedBy  the user making the change
 * @param businessId the business
 * @param clientIp   the caller's IP address, for the audit log
 */
public record MemberRolesChange(
        @NotNull UUID userId,
        @NotEmpty @Size(max = MAX_ROLE_ENTRIES) List<@NotNull @Valid RoleReq> roles,
        @NotNull UUID changedBy,
        @NotNull UUID businessId,
        @NotBlank String clientIp
) {

    /**
     * Checks every part, since Bean Validation doesn't run when a record is built, then keeps an unmodifiable copy of
     * {@code roles}.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a part
     *                                                             is null or blank, or {@code roles} holds fewer
     *                                                             than one or more than {@code MAX_ROLE_ENTRIES}
     * @throws NullPointerException when {@code roles} holds a null entry
     */
    public MemberRolesChange {
        Guards.requireNonNull(userId, FIELD_USER_ID);
        Guards.requireNonNull(roles, FIELD_ROLES);
        Guards.requireBetween(roles.size(), MIN_ROLE_ENTRIES, MAX_ROLE_ENTRIES, FIELD_ROLES);
        Guards.requireNonNull(changedBy, FIELD_CHANGED_BY);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNotBlank(clientIp, FIELD_CLIENT_IP);
        roles = List.copyOf(roles);
    }

    /**
     * Describes the change without the client IP.
     *
     * @return the log-safe description
     */
    @Override
    public String toString() {
        return String.format(MEMBER_ROLES_CHANGE_TO_STRING_FORMAT, userId, roles, changedBy, businessId);
    }
}
