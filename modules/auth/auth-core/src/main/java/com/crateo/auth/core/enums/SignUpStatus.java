package com.crateo.auth.core.enums;

/**
 * How far a sign-up's saga has got: the last step done. The steps run in this order, each from the status before it;
 * the saga stops at {@code COMPLETED}, or at {@code FAILED} when its last attempt fails.
 */
public enum SignUpStatus {

    /** The user and the sign-up row exist; next, CustomerModule creates the business. */
    USER_CREATED,

    /** The business exists; next, InventoryModule creates its default location. */
    BUSINESS_CREATED,

    /** The default location exists; next, the Owner membership is created here. */
    LOCATION_CREATED,

    /** The Owner membership exists; next, VerificationModule emails the verification link. */
    MEMBERSHIP_CREATED,

    /** Every step is done. */
    COMPLETED,

    /** The last attempt failed; nothing retries it. */
    FAILED
}
