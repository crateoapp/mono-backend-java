package com.crateo.auth.core.model.member;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;

import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.page.CursorPageRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A request for one page of a business's members.
 *
 * @param businessId  the business
 * @param status      the only status to list, or {@code null} for every member
 * @param pageRequest the page asked for
 */
public record MemberListQuery(
        @NotNull UUID businessId,
        @Nullable MembershipStatus status,
        @NotNull @Valid CursorPageRequest pageRequest
) {

    /**
     * Checks the required parts, since Bean Validation doesn't run when a record is built.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code businessId} or {@code pageRequest} is null
     */
    public MemberListQuery {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(pageRequest, FIELD_PAGE_REQUEST);
    }
}
