package com.crateo.auth.core.enums;

/**
 * How {@code POST /sign-in} ended, so a client knows which part of the response to read.
 */
public enum SignInStatus {

    /** Signed in to the user's only business: read {@code tokens}. */
    SIGNED_IN,

    /** The user has several businesses: read {@code selection} and call {@code POST /sign-in/business}. */
    BUSINESS_SELECTION_REQUIRED
}
