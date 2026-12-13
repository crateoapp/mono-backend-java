package com.crateo.auth.core.enums;

/**
 * Which public endpoint an IP's bucket counts, so heavy refreshing never uses up sign-in attempts.
 */
public enum RateLimitScope {

    /** Sign-in and choosing a business. */
    SIGN_IN,

    /** Refresh and sign-out. */
    REFRESH,

    /** Owner sign-up. */
    SIGN_UP,

    /** Using an email-verification link. */
    EMAIL_VERIFY,

    /** Asking for a new email-verification link. */
    EMAIL_RESEND,

    /** Asking for a password-reset link. */
    PASSWORD_RESET,

    /** Choosing a new password with a password-reset link. */
    PASSWORD_RESET_CONFIRM,

    /** Inviting someone to a business; limited per business, not per IP. */
    INVITE,

    /** Inspecting and accepting an invite link. */
    INVITE_ACCEPT
}
