package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.FIELD_INVITE;
import static com.crateo.auth.core.constant.role.RoleConstants.FIELD_ROLES;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * One invite on a page of the business's invites, with the roles it grants.
 *
 * @param invite the invite
 * @param roles  the roles it grants, by location; kept as an unmodifiable copy
 */
public record ListedInvite(@NotNull @Valid InviteRow invite, @NotNull List<@NotNull InviteRoleRow> roles) {

    /**
     * Checks both parts, since Bean Validation doesn't run when a record is built, then keeps an unmodifiable copy of
     * {@code roles}.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a part
     *                                                             is null
     * @throws NullPointerException when {@code roles} holds a null entry
     */
    public ListedInvite {
        Guards.requireNonNull(invite, FIELD_INVITE);
        Guards.requireNonNull(roles, FIELD_ROLES);
        roles = List.copyOf(roles);
    }
}
