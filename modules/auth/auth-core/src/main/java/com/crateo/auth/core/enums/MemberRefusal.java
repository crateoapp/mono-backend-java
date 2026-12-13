package com.crateo.auth.core.enums;

import static com.crateo.auth.core.constant.invite.InviteConstants.DETAIL_ALREADY_MEMBER;
import static com.crateo.auth.core.constant.invite.InviteConstants.DETAIL_MEMBER_DEACTIVATED;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.platform.contracts.error.CrateoException;

/**
 * The audit outcome and error for inviting, or accepting as, someone who is already a member.
 */
public enum MemberRefusal {

    /** The email is an active member's. */
    ALREADY_MEMBER(AuditOutcome.ALREADY_MEMBER, AuthErrorCode.ALREADY_MEMBER, DETAIL_ALREADY_MEMBER),

    /** The email is a deactivated member's, who is reactivated rather than invited. */
    MEMBER_DEACTIVATED(AuditOutcome.MEMBER_DEACTIVATED, AuthErrorCode.MEMBER_DEACTIVATED, DETAIL_MEMBER_DEACTIVATED);

    private final AuditOutcome outcome;
    private final AuthErrorCode errorCode;
    private final String detail;

    /**
     * Creates a refusal.
     *
     * @param outcome   the audit outcome
     * @param errorCode the error's code
     * @param detail    the error's client-visible message
     */
    MemberRefusal(AuditOutcome outcome, AuthErrorCode errorCode, String detail) {
        this.outcome = outcome;
        this.errorCode = errorCode;
        this.detail = detail;
    }

    /**
     * Returns the refusal for a membership with {@code status}.
     *
     * @param status the stored {@code MembershipStatus} name
     * @return the refusal
     */
    public static MemberRefusal forStatus(String status) {
        return MembershipStatus.DEACTIVATED.name().equals(status) ? MEMBER_DEACTIVATED : ALREADY_MEMBER;
    }

    /**
     * Returns the outcome to audit.
     *
     * @return the {@code outcome}
     */
    public AuditOutcome outcome() {
        return outcome;
    }

    /**
     * Builds the error to throw.
     *
     * @return a {@code CrateoException} with this refusal's code and detail
     */
    public CrateoException exception() {
        return new CrateoException(errorCode, detail);
    }
}
