package com.crateo.auth.core.service.member;

import com.crateo.auth.core.model.member.ListedMember;
import com.crateo.auth.core.model.member.MemberListQuery;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.page.CursorPage;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Lists a business's members. Call it in the business's scope.
 */
@Validated
public interface MemberQueryService {

    /**
     * Returns one page of the business's members, by join time in the page request's direction, each with the roles
     * they hold.
     *
     * @param query the business, optional status and page asked for
     * @return the page
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when the cursor is not one this list
     *                                      returned, or was read in the other direction
     */
    CursorPage<ListedMember> list(@NotNull @Valid MemberListQuery query);
}
