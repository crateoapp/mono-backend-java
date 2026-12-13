package com.crateo.auth.core.model.member;

import static com.crateo.auth.core.constant.member.MemberConstants.FIELD_CHANGED_BY;
import static com.crateo.auth.core.constant.member.MemberConstants.FIELD_STATUS;
import static com.crateo.auth.core.constant.member.MemberConstants.MEMBER_CHANGE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.security.RateLimitConstants.FIELD_CLIENT_IP;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;

import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * A request to change a member's status in a business.
 *
 * @param userId     the member
 * @param status     the new status
 * @param changedBy  the user making the change
 * @param businessId the business
 * @param clientIp   the caller's IP address, for the audit log
 */
public record MemberChange(
        @NotNull UUID userId,
        @NotNull MembershipStatus status,
        @NotNull UUID changedBy,
        @NotNull UUID businessId,
        @NotBlank String clientIp
) {

    /**
     * Checks every part, since Bean Validation doesn't run when a record is built.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a part
     *                                                             is null or blank
     */
    public MemberChange {
        Guards.requireNonNull(userId, FIELD_USER_ID);
        Guards.requireNonNull(status, FIELD_STATUS);
        Guards.requireNonNull(changedBy, FIELD_CHANGED_BY);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNotBlank(clientIp, FIELD_CLIENT_IP);
    }

    /**
     * Describes the change without the client IP.
     *
     * @return the log-safe description
     */
    @Override
    public String toString() {
        return String.format(MEMBER_CHANGE_TO_STRING_FORMAT, userId, status, changedBy, businessId);
    }
}
