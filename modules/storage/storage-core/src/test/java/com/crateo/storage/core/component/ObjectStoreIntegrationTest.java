package com.crateo.storage.core.component;

import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static com.crateo.storage.core.StorageTestFixtures.BUCKET;
import static com.crateo.storage.core.StorageTestFixtures.BUCKET_PROPERTY;
import static com.crateo.storage.core.StorageTestFixtures.BUSINESS_ID;
import static com.crateo.storage.core.StorageTestFixtures.ENDPOINT_PROPERTY;
import static com.crateo.storage.core.StorageTestFixtures.LOGO_SIDE;
import static com.crateo.storage.core.StorageTestFixtures.REGION;
import static com.crateo.storage.core.StorageTestFixtures.REGION_PROPERTY;
import static com.crateo.storage.core.StorageTestFixtures.png;
import static com.crateo.storage.core.StorageTestFixtures.property;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_PNG;
import static com.crateo.storage.core.constant.FileConstants.PUBLIC_CACHE_CONTROL;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.test.containers.S3MockContainer;
import com.crateo.platform.test.containers.TestContainers;
import com.crateo.storage.core.config.StorageConfiguration;
import com.crateo.storage.core.enums.FileVisibility;
import com.crateo.storage.core.model.CheckedFile;
import com.crateo.storage.core.util.ObjectKeys;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.http.HttpHeaders;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * Runs {@code ObjectStore}, wired by {@code StorageConfiguration} in emulator mode, against S3Mock: a public object is
 * served at its permanent link without credentials and with the year-long cache header, a private one through its
 * signed link, and a deleted one is gone. S3Mock checks no credentials, so the bucket policy that keeps
 * {@code private/} closed in AWS is not tested here.
 */
@Tag(INTEGRATION)
@Testcontainers
class ObjectStoreIntegrationTest {

    @Container
    private static final S3MockContainer S3_MOCK = TestContainers.s3Mock();

    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    private final byte[] content = png(LOGO_SIDE, LOGO_SIDE);

    /**
     * Creates the bucket every test uses.
     */
    @BeforeAll
    static void createBucket() {
        runner().run(context -> context.getBean(S3Client.class).createBucket(request -> request.bucket(BUCKET)));
    }

    /**
     * Verifies a public object is served at its permanent link, with no credentials, as uploaded and with
     * {@code PUBLIC_CACHE_CONTROL}.
     */
    @Test
    void servesPublicObjectsAtTheirPermanentLink() {
        runner().run(context -> {
            ObjectStore objectStore = context.getBean(ObjectStore.class);
            String key = ObjectKeys.of(FileVisibility.PUBLIC, BUSINESS_ID, Ids.newId());
            objectStore.put(key, new CheckedFile(CONTENT_TYPE_PNG, FileVisibility.PUBLIC), content);

            HttpResponse<byte[]> response = get(objectStore.publicUrl(key).url());

            assertThat(response.statusCode()).isEqualTo(HttpURLConnection.HTTP_OK);
            assertThat(response.body()).isEqualTo(content);
            assertThat(response.headers().firstValue(HttpHeaders.CONTENT_TYPE)).contains(CONTENT_TYPE_PNG);
            assertThat(response.headers().firstValue(HttpHeaders.CACHE_CONTROL)).contains(PUBLIC_CACHE_CONTROL);
        });
    }

    /**
     * Verifies a private object is served through its signed link, without the public cache header.
     */
    @Test
    void servesPrivateObjectsThroughSignedLinks() {
        runner().run(context -> {
            ObjectStore objectStore = context.getBean(ObjectStore.class);
            String key = ObjectKeys.of(FileVisibility.PRIVATE, BUSINESS_ID, Ids.newId());
            objectStore.put(key, new CheckedFile(CONTENT_TYPE_PNG, FileVisibility.PRIVATE), content);

            HttpResponse<byte[]> response = get(objectStore.presignGet(key).url());

            assertThat(response.statusCode()).isEqualTo(HttpURLConnection.HTTP_OK);
            assertThat(response.body()).isEqualTo(content);
            assertThat(response.headers().firstValue(HttpHeaders.CACHE_CONTROL)).isEmpty();
        });
    }

    /**
     * Verifies a deleted object is gone from its link, and deleting it again succeeds.
     */
    @Test
    void deletesObjects() {
        runner().run(context -> {
            ObjectStore objectStore = context.getBean(ObjectStore.class);
            String key = ObjectKeys.of(FileVisibility.PUBLIC, BUSINESS_ID, Ids.newId());
            objectStore.put(key, new CheckedFile(CONTENT_TYPE_PNG, FileVisibility.PUBLIC), content);

            objectStore.delete(key);
            objectStore.delete(key);

            assertThat(get(objectStore.publicUrl(key).url()).statusCode()).isEqualTo(HttpURLConnection.HTTP_NOT_FOUND);
        });
    }

    /**
     * Builds a context holding {@code StorageConfiguration} and {@code ObjectStore}, pointed at the container.
     *
     * @return the runner
     */
    private static ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withUserConfiguration(StorageConfiguration.class, ObjectStore.class)
                .withPropertyValues(property(BUCKET_PROPERTY, BUCKET), property(REGION_PROPERTY, REGION),
                        property(ENDPOINT_PROPERTY, S3_MOCK.endpoint()));
    }

    /**
     * Downloads {@code url} with a plain, unsigned {@code GET}.
     *
     * @param url the link
     * @return the response
     * @throws IOException          when the request fails
     * @throws InterruptedException when the thread is interrupted while waiting
     */
    private static HttpResponse<byte[]> get(String url) throws IOException, InterruptedException {
        return HTTP_CLIENT.send(HttpRequest.newBuilder(URI.create(url)).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
    }
}
