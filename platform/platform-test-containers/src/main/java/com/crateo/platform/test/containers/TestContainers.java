package com.crateo.platform.test.containers;

import static com.crateo.platform.test.containers.ContainerConstants.MYSQL_IMAGE;
import static com.crateo.platform.test.containers.ContainerConstants.REDIS_IMAGE;
import static com.crateo.platform.test.containers.ContainerConstants.REDIS_PORT;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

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
     * Returns a new Redis container on {@code REDIS_IMAGE}, exposing {@code REDIS_PORT}.
     *
     * @return the unstarted container
     */
    public static GenericContainer<?> redis() {
        return new GenericContainer<>(DockerImageName.parse(REDIS_IMAGE)).withExposedPorts(REDIS_PORT);
    }
}
