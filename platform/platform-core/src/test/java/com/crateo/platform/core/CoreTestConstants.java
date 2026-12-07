package com.crateo.platform.core;

/**
 * Constants shared by {@code platform-core}'s tests.
 */
public final class CoreTestConstants {

    /**
     * JUnit tag for tests that start Docker containers. Skipped by a plain local build; CI always runs them (see
     * {@code test.excludedGroups} in the parent {@code pom.xml}).
     */
    public static final String INTEGRATION = "integration";

    /**
     * Not instantiable.
     */
    private CoreTestConstants() {
    }
}
