package com.crateo.platform.test.containers;

import static com.crateo.platform.test.containers.ContainerConstants.REDIS_IMAGE;
import static com.crateo.platform.test.containers.ContainerConstants.REDIS_PORT;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * A Redis container on {@code REDIS_IMAGE}, exposing {@code REDIS_PORT}. A concrete type, so callers hold it without
 * a wildcard {@code GenericContainer<?>}.
 */
public class RedisContainer extends GenericContainer<RedisContainer> {

    /**
     * Creates the unstarted container.
     */
    public RedisContainer() {
        super(DockerImageName.parse(REDIS_IMAGE));
        withExposedPorts(REDIS_PORT);
    }
}
