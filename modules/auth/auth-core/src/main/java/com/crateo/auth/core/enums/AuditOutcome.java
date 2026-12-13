package com.crateo.auth.core.enums;

/**
 * How a security audit event ended.
 */
public enum AuditOutcome {

    /** It worked. */
    SUCCESS,

    /** The password was right and the user has several businesses: a selection token was issued. */
    BUSINESS_SELECTION_REQUIRED,

    /** Unknown email or wrong password. */
    INVALID_CREDENTIALS,

    /** The email had no attempts left after repeated failures. */
    LOCKED_OUT,

    /** The password was right, but the user has no active membership with a role (in the chosen business). */
    NO_ACTIVE_MEMBERSHIP,

    /** The selection token was invalid or expired. */
    INVALID_SELECTION,

    /** No refresh token matched. */
    TOKEN_UNKNOWN,

    /** The refresh token had expired. */
    TOKEN_EXPIRED,

    /** The refresh token's family was revoked (sign-out, reuse, or lost membership). */
    TOKEN_REVOKED,

    /** An already-rotated refresh token came back within the grace period: a client retry, family kept. */
    TOKEN_RETRIED,

    /** An already-rotated refresh token came back after the grace period: likely theft, family revoked. */
    TOKEN_REUSED,

    /** A sign-up named an email that already has an account; nothing was created, and the caller wasn't told. */
    EMAIL_TAKEN,

    /** The password was right, but the email is not verified yet: no session was opened. */
    EMAIL_UNVERIFIED,

    /**
     * The email-verification, password-reset or invite link was unknown, expired, already used or replaced by a newer
     * one, or its invite was no longer pending.
     */
    VERIFICATION_TOKEN_INVALID,

    /** An email about the account's address was due within the email's cooldown; nothing was sent. */
    RESEND_COOLDOWN,

    /**
     * A new verification link was asked for an email with no account, or while the sign-up is still sending the first
     * link; nothing was sent.
     */
    RESEND_NOT_NEEDED,

    /**
     * Someone signed up with, or asked to verify, an address already verified: its owner was sent the
     * {@code ACCOUNT_EXISTS} email linking to sign-in.
     */
    ACCOUNT_EXISTS_SENT,

    /** A password-reset link was asked for an email with no account; nothing was sent, and the caller wasn't told. */
    NO_ACCOUNT,

    /** An invite, or its acceptance, named an active member's email; nothing changed. */
    ALREADY_MEMBER,

    /** An invite, or its acceptance, named a deactivated member's email; nothing changed. */
    MEMBER_DEACTIVATED,

    /** The invite to accept or revoke wasn't a pending invite of the business. */
    INVITE_NOT_PENDING,

    /** A user tried to deactivate themselves; nothing changed. */
    SELF_DEACTIVATION,

    /** The member to deactivate is the business's only active owner; nothing changed. */
    LAST_OWNER,

    /** The user isn't a member of the business. */
    MEMBER_NOT_FOUND
}
