package com.crateo.auth.core.service;

import com.crateo.auth.core.model.MemberChange;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.OptionalLong;
import org.springframework.validation.annotation.Validated;

/**
 * Writes membership status changes, each in its own short transaction. Call it in the business's scope.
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
}
