package com.crateo.platform.test.containers;

import static com.crateo.platform.test.containers.ContainerConstants.HTTP_ENDPOINT_FORMAT;
import static com.crateo.platform.test.containers.ContainerConstants.ONCE;
import static com.crateo.platform.test.containers.ContainerConstants.S3MOCK_IMAGE;
import static com.crateo.platform.test.containers.ContainerConstants.S3MOCK_PORT;
import static com.crateo.platform.test.containers.ContainerConstants.S3MOCK_STARTED_LOG;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * An S3Mock container on {@code S3MOCK_IMAGE}, exposing {@code S3MOCK_PORT} over HTTP and ready once it logs its
 * start. It accepts any credentials and serves objects without checking them.
 */
public class S3MockContainer extends GenericContainer<S3MockContainer> {

    /**
     * Creates the unstarted container.
     */
    public S3MockContainer() {
        super(DockerImageName.parse(S3MOCK_IMAGE));
        addExposedPort(S3MOCK_PORT);
        setWaitStrategy(Wait.forLogMessage(S3MOCK_STARTED_LOG, ONCE));
    }

    /**
     * Returns the URL the host reaches the emulator at, e.g. {@code http://localhost:49153}.
     *
     * @return the endpoint
     */
    public String endpoint() {
        return String.format(HTTP_ENDPOINT_FORMAT, getHost(), getMappedPort(S3MOCK_PORT));
    }
}
