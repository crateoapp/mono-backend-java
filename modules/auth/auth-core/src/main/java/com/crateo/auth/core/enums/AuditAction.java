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

    /** Sending a new email-verification link: asked for, or after an unverified user's sign-in. */
    RESEND_VERIFICATION
}
