package com.crateo.platform.test.containers;

import static com.crateo.platform.test.containers.ContainerConstants.MYSQL_IMAGE;

import org.testcontainers.mysql.MySQLContainer;

/**
 * Builds the containers integration tests run against, so every module tests on the same images. Each call returns a
 * new, unstarted container; the test starts it ({@code @Container}, or {@code start()} for one shared by a JVM).
 */
public final class TestContainers {

    /**
     * Not instantiable.
     */
    private TestContainers() {
    }

    /**
     * Returns a new MySQL container on {@code MYSQL_IMAGE}.
     *
     * @return the unstarted container
     */
    public static MySQLContainer mysql() {
        return new MySQLContainer(MYSQL_IMAGE);
    }

    /**
     * Returns a new {@code RedisContainer}.
     *
     * @return the unstarted container
     */
    public static RedisContainer redis() {
        return new RedisContainer();
    }

    /**
     * Returns a new {@code S3MockContainer}.
     *
     * @return the unstarted container
     */
    public static S3MockContainer s3Mock() {
        return new S3MockContainer();
    }
}
