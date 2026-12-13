package com.crateo.auth.core.service.member;

import com.crateo.auth.core.model.member.MemberChange;
import com.crateo.auth.core.model.member.MemberRolesChange;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.OptionalLong;
import org.springframework.validation.annotation.Validated;

/**
 * Writes membership status and role changes, each in its own short transaction. Call it in the business's scope.
 */
@Validated
public interface MemberRecordService {

    /**
     * Deactivates the member and raises their authorization version, in one transaction that locks the business's
     * active owners.
     *
     * @param change the member, business and caller
     * @return the member's new authorization version, or empty when they were already deactivated
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code AUTH_LAST_OWNER}, or {@code COMMON_NOT_FOUND} when the user
     *                                      isn't a member of the business
     */
    OptionalLong deactivate(@NotNull @Valid MemberChange change);

    /**
     * Reactivates the deactivated member.
     *
     * @param change the member, business and caller
     * @return {@code true} when reactivated, {@code false} when they were already active
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the user isn't a member of the business
     */
    boolean reactivate(@NotNull @Valid MemberChange change);

    /**
     * Replaces the member's roles and raises their authorization version, in one transaction that locks the
     * business's active owners. Roles equal to the held ones are left as they are.
     *
     * @param change the member, new roles, business and caller; the roles already checked by {@code RoleSetValidator}
     * @return the member's new authorization version, or empty when the roles were unchanged
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code AUTH_LAST_OWNER} when the new roles drop the only active
     *                                      owner's {@code OWNER}, or {@code COMMON_NOT_FOUND} when the user isn't a
     *                                      member of the business
     */
    OptionalLong changeRoles(@NotNull @Valid MemberRolesChange change);
}
