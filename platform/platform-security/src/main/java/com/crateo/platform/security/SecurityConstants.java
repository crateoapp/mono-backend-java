package com.crateo.platform.security;

/**
 * Constants for {@code platform-security}. Shared contract constants live in
 * {@code com.crateo.platform.contracts.Constants}; this class holds only what the security layer needs.
 */
public final class SecurityConstants {

    /* ---------- Problem details (client-visible, fixed text) ---------- */
    public static final String DETAIL_UNAUTHENTICATED = "Sign in to continue";
    public static final String DETAIL_FORBIDDEN = "You do not have permission to do this";

    /**
     * Not instantiable.
     */
    private SecurityConstants() {
    }
}
