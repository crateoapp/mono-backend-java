package com.crateo.storage.core.component;

import static com.crateo.storage.core.StorageTestFixtures.BUCKET;
import static com.crateo.storage.core.StorageTestFixtures.BUSINESS_ID;
import static com.crateo.storage.core.StorageTestFixtures.PRESIGN_TTL;
import static com.crateo.storage.core.StorageTestFixtures.properties;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_PNG;
import static com.crateo.storage.core.constant.FileConstants.PUBLIC_CACHE_CONTROL;
import static com.crateo.storage.core.constant.StorageConstants.EMULATOR_ACCESS_KEY_ID;
import static com.crateo.storage.core.constant.StorageConstants.EMULATOR_SECRET_ACCESS_KEY;
import static com.crateo.storage.core.constant.StorageConstants.PUBLIC_URL_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.storage.api.dto.result.FileUrlResult;
import com.crateo.storage.core.config.StorageProperties;
import com.crateo.storage.core.enums.FileVisibility;
import com.crateo.storage.core.model.CheckedFile;
import com.crateo.storage.core.util.ObjectKeys;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * Unit tests for {@code ObjectStore} over a mocked S3 client and a real presigner, which signs offline: what each
 * upload and delete asks S3 for, the public link, and the signed link's lifetime.
 */
class ObjectStoreTest {

    private static final byte[] CONTENT = {1, 2, 3};
    private static final String SIGNATURE_PARAMETER = "X-Amz-Signature=";
    /** SigV4 signs whole seconds, so the expiry can be up to a second before {@code now + ttl}. */
    private static final Duration SIGNING_PRECISION = Duration.ofSeconds(1);

    private final S3Client s3Client = mock(S3Client.class);
    private final StorageProperties properties = properties(null, null);
    private final S3Presigner s3Presigner = S3Presigner.builder()
            .region(Region.of(properties.s3().region()))
            .credentialsProvider(StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(EMULATOR_ACCESS_KEY_ID, EMULATOR_SECRET_ACCESS_KEY)))
            .build();
    private final ObjectStore objectStore = new ObjectStore(s3Client, s3Presigner, properties);
    private final String publicKey = ObjectKeys.of(FileVisibility.PUBLIC, BUSINESS_ID, Ids.newId());
    private final String privateKey = ObjectKeys.of(FileVisibility.PRIVATE, BUSINESS_ID, Ids.newId());

    /**
     * Verifies a public upload goes to the bucket under its key with its type and the year-long cache header.
     */
    @Test
    void putsPublicObjectsWithTheCacheHeader() {
        objectStore.put(publicKey, new CheckedFile(CONTENT_TYPE_PNG, FileVisibility.PUBLIC), CONTENT);

        PutObjectRequest request = capturedPut();
        assertThat(request.bucket()).isEqualTo(BUCKET);
        assertThat(request.key()).isEqualTo(publicKey);
        assertThat(request.contentType()).isEqualTo(CONTENT_TYPE_PNG);
        assertThat(request.cacheControl()).isEqualTo(PUBLIC_CACHE_CONTROL);
    }

    /**
     * Verifies a private upload carries no cache header.
     */
    @Test
    void putsPrivateObjectsWithoutTheCacheHeader() {
        objectStore.put(privateKey, new CheckedFile(CONTENT_TYPE_PNG, FileVisibility.PRIVATE), CONTENT);

        assertThat(capturedPut().cacheControl()).isNull();
    }

    /**
     * Verifies a delete asks S3 to remove the key from the bucket.
     */
    @Test
    void deletesTheKey() {
        objectStore.delete(publicKey);

        ArgumentCaptor<DeleteObjectRequest> request = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client).deleteObject(request.capture());
        assertThat(request.getValue().bucket()).isEqualTo(BUCKET);
        assertThat(request.getValue().key()).isEqualTo(publicKey);
    }

    /**
     * Verifies a public link is the public base URL then the key, and never expires.
     */
    @Test
    void publicUrlIsPermanent() {
        FileUrlResult result = objectStore.publicUrl(publicKey);

        assertThat(result.url())
                .isEqualTo(String.format(PUBLIC_URL_FORMAT, properties.s3().publicUrlBase(), publicKey));
        assertThat(result.expiresAt()).isNull();
    }

    /**
     * Verifies a signed link names the key, carries a signature, and expires {@code presign-ttl} from now.
     */
    @Test
    void presignGetSignsForTheTtl() {
        Instant before = Instant.now().minus(SIGNING_PRECISION);

        FileUrlResult result = objectStore.presignGet(privateKey);

        assertThat(result.url()).contains(privateKey).contains(SIGNATURE_PARAMETER);
        assertThat(result.expiresAt()).isBetween(before.plus(PRESIGN_TTL), Instant.now().plus(PRESIGN_TTL));
    }

    /**
     * Returns the one upload sent to S3.
     *
     * @return the request
     */
    private PutObjectRequest capturedPut() {
        ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(request.capture(), any(RequestBody.class));
        return request.getValue();
    }
}
