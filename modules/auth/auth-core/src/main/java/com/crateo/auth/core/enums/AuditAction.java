package com.crateo.auth.core.enums;

/**
 * What a security audit event records the user trying to do.
 */
public enum AuditAction {

    /** Signing in with email and password. */
    SIGN_IN,

    /** Choosing a business after signing in, for a user with several. */
    SELECT_BUSINESS,

    /** Exchanging a refresh token for new tokens. Only failures are recorded; successes happen every 15 minutes. */
    REFRESH,

    /** Signing out, which revokes the refresh token's family. */
    SIGN_OUT,

    /** Signing up as the owner of a new business. */
    SIGN_UP,

    /** Using an email-verification link. */
    VERIFY_EMAIL,

    /**
     * Sending an email about the account's address: a new verification link (asked for, after an unverified user's
     * sign-in, or on a sign-up with the address again) or, for a verified address, the {@code ACCOUNT_EXISTS} email.
     */
    RESEND_VERIFICATION,

    /** Asking for a password-reset link. */
    REQUEST_PASSWORD_RESET,

    /** Choosing a new password with a password-reset link, which also signs the user out everywhere. */
    RESET_PASSWORD,

    /** Inviting someone to join a business with roles there. */
    INVITE_USER,

    /** Accepting an invite with its link. */
    ACCEPT_INVITE,

    /** Withdrawing a pending invite. */
    REVOKE_INVITE,

    /** Taking a member's access to the business away. */
    DEACTIVATE_MEMBER,

    /** Giving a deactivated member their access back. */
    REACTIVATE_MEMBER,

    /** Replacing the roles a member holds in the business. */
    CHANGE_MEMBER_ROLES
}
