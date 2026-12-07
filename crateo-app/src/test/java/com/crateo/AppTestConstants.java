package com.crateo;

/**
 * Constants shared by {@code crateo-app}'s tests.
 */
public final class AppTestConstants {

    /**
     * JUnit tag for tests that start Docker containers. Skipped by a plain local build; CI always runs them (see
     * {@code test.excludedGroups} in the parent {@code pom.xml}).
     */
    public static final String INTEGRATION = "integration";

    /**
     * Not instantiable.
     */
    private AppTestConstants() {
    }
}
