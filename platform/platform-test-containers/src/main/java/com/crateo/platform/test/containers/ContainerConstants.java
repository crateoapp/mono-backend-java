package com.crateo.platform.test.containers;

/**
 * Constants shared by every module's integration tests: the JUnit tag and the container images and ports.
 */
public final class ContainerConstants {

    /**
     * JUnit tag for tests that start Docker containers. Skipped by a plain local build; CI always runs them (see
     * {@code test.excludedGroups} in the parent {@code pom.xml}).
     */
    public static final String INTEGRATION = "integration";

    /** The same MySQL version as {@code compose.yaml}. */
    public static final String MYSQL_IMAGE = "mysql:8.4";
    public static final int MYSQL_PORT = 3306;

    /** The same Redis version as {@code compose.yaml}, on the smaller Alpine image. */
    public static final String REDIS_IMAGE = "redis:7.4-alpine";
    public static final int REDIS_PORT = 6379;

    /** The same S3 emulator as {@code compose.yaml}. */
    public static final String S3MOCK_IMAGE = "adobe/s3mock:5.2.3";
    public static final int S3MOCK_PORT = 9090;
    /** The line S3Mock logs once it serves requests. */
    public static final String S3MOCK_STARTED_LOG = ".*Started S3MockApplication.*";
    public static final int ONCE = 1;
    /** A container's HTTP endpoint on the host: host, then mapped port. */
    public static final String HTTP_ENDPOINT_FORMAT = "http://%s:%d";

    /**
     * Not instantiable.
     */
    private ContainerConstants() {
    }
}
