package com.crateo.auth.core.service.invite;

import com.crateo.auth.core.model.invite.InviteListQuery;
import com.crateo.auth.core.model.invite.ListedInvite;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.page.CursorPage;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Lists a business's invites. Call it in the business's scope.
 */
@Validated
public interface InviteQueryService {

    /**
     * Returns one page of the business's invites, by send time in the page request's direction, each with the roles
     * it grants. A pending invite whose link has expired stays pending until it is replaced or revoked.
     *
     * @param query the business, optional status and page asked for
     * @return the page
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when the cursor is not one this list
     *                                      returned, or was read in the other direction
     */
    CursorPage<ListedInvite> list(@NotNull @Valid InviteListQuery query);
}
