package com.crateo.auth.core.service;

import com.crateo.auth.core.model.MemberChange;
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
}
