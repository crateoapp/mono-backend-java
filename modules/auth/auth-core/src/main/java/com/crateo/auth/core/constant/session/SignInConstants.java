package com.crateo.auth.core.constant.session;

/**
 * Constants for sign-in: client-visible messages and field names.
 */
public final class SignInConstants {

    /* ---------- Messages ---------- */

    /**
     * Client-visible detail of {@code AUTH_INVALID_CREDENTIALS}: the same for an unknown email, a wrong password and
     * a user with no active business, so no response tells whether an account exists.
     */
    public static final String DETAIL_INVALID_CREDENTIALS = "The email or password is incorrect";
    /** Client-visible detail of {@code AUTH_INVALID_BUSINESS_SELECTION}. */
    public static final String DETAIL_INVALID_BUSINESS_SELECTION = "Sign in again and choose one of your businesses";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_TOKENS = "tokens";
    public static final String FIELD_SELECTION = "selection";
    public static final String FIELD_BUSINESS_IDS = "businessIds";

    /**
     * Not instantiable.
     */
    private SignInConstants() {
    }
}
