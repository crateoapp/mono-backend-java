package com.crateo.platform.security.testsupport;

/**
 * Constants shared by {@code platform-security}'s tests.
 */
public final class SecurityTestConstants {

    /** The token settings the tests sign with and the decoder expects. */
    public static final String ISSUER = "crateo-auth";
    public static final String AUDIENCE = "crateo-api";
    public static final String OTHER_ISSUER = "someone-else";
    public static final String OTHER_AUDIENCE = "another-api";
    public static final String KEY_ID = "test-key";
    public static final String OTHER_KEY_ID = "unknown-key";

    /**
     * Not instantiable.
     */
    private SecurityTestConstants() {
    }
}
