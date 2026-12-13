package com.crateo.auth.core.model.member;

import static com.crateo.auth.core.constant.member.MemberConstants.FIELD_MEMBER;
import static com.crateo.auth.core.constant.role.RoleConstants.FIELD_ROLES;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * One member on a page of the business's members, with the roles they hold.
 *
 * @param member the member
 * @param roles  the roles they hold, by location; kept as an unmodifiable copy
 */
public record ListedMember(@NotNull @Valid MemberRow member, @NotNull List<@NotNull HeldRole> roles) {

    /**
     * Checks both parts, since Bean Validation doesn't run when a record is built, then keeps an unmodifiable copy of
     * {@code roles}.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a part
     *                                                             is null
     * @throws NullPointerException when {@code roles} holds a null entry
     */
    public ListedMember {
        Guards.requireNonNull(member, FIELD_MEMBER);
        Guards.requireNonNull(roles, FIELD_ROLES);
        roles = List.copyOf(roles);
    }
}
