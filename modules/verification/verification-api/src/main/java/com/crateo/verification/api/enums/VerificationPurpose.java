package com.crateo.verification.api.enums;

/**
 * What a verification token proves. A token is issued for one purpose and is accepted only for that purpose.
 */
public enum VerificationPurpose {

    /** The user owns the email address: sent at sign-up, required before the first sign-in. */
    EMAIL_VERIFICATION,

    /** The user may set a new password: sent on request, works once and only for a short time. */
    PASSWORD_RESET,

    /** The holder may accept an invite to join a business: sent by a business, works once, for a few days. */
    INVITE
}
