package com.crateo.auth.core.service.member;

import com.crateo.auth.core.model.member.MemberChange;
import com.crateo.auth.core.model.member.MemberRolesChange;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Manages a business's members. Call it in the business's scope.
 */
@Validated
public interface MemberService {

    /**
     * Sets the member's status; a member who already has it is left as is. A deactivated member's access tokens are
     * refused and their cached access dropped after commit.
     *
     * @param change the member, new status, business and caller
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code AUTH_CANNOT_DEACTIVATE_SELF}, {@code AUTH_LAST_OWNER}, or
     *                                      {@code COMMON_NOT_FOUND} when the user isn't a member of the business
     */
    void changeStatus(@NotNull @Valid MemberChange change);

    /**
     * Replaces the member's roles; roles equal to the held ones are left as they are. After a change the member's
     * access tokens are refused and their cached access dropped, so their next refresh carries the new roles.
     *
     * @param change the member, new roles, business and caller
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when the roles break a role rule
     *                                      or name a location that isn't the business's active one,
     *                                      {@code AUTH_LAST_OWNER} when they drop the only active owner's
     *                                      {@code OWNER}, or {@code COMMON_NOT_FOUND} when the user isn't a member
     *                                      of the business
     */
    void changeRoles(@NotNull @Valid MemberRolesChange change);
}
