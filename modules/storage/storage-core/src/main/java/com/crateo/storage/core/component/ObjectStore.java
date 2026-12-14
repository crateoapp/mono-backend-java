package com.crateo.storage.core.component;

import static com.crateo.storage.api.StorageApiConstants.MAX_FILE_BYTES;
import static com.crateo.storage.api.StorageApiConstants.MIN_FILE_BYTES;
import static com.crateo.storage.core.constant.FileConstants.PUBLIC_CACHE_CONTROL;
import static com.crateo.storage.core.constant.StorageConstants.PUBLIC_URL_FORMAT;

import com.crateo.storage.api.dto.result.FileUrlResult;
import com.crateo.storage.core.config.StorageProperties;
import com.crateo.storage.core.enums.FileVisibility;
import com.crateo.storage.core.model.CheckedFile;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

/**
 * The only class that talks to S3: puts and deletes objects in the one bucket, and builds their links. {@code put}
 * and {@code delete} are network calls, so never make one inside a database transaction; links are built locally.
 */
@Component
@Validated
public class ObjectStore {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final StorageProperties properties;
    private final String publicUrlBase;

    /**
     * Creates the store.
     *
     * @param s3Client    the S3 client
     * @param s3Presigner signs download links
     * @param properties  the bucket, link lifetime and public base URL
     */
    public ObjectStore(S3Client s3Client, S3Presigner s3Presigner, StorageProperties properties) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
        this.properties = properties;
        this.publicUrlBase = properties.s3().publicUrlBase();
    }

    /**
     * Uploads {@code content} under {@code key}, replacing any object already there, served with
     * {@code checked.contentType()}. A public object is also served with {@code PUBLIC_CACHE_CONTROL}.
     *
     * @param key     the object key
     * @param content the bytes
     * @param checked the file's type and visibility
     * @throws software.amazon.awssdk.core.exception.SdkException when S3 cannot be reached or refuses the upload
     */
    public void put(
            @NotBlank String key,
            @NotNull @Valid CheckedFile checked,
            @NotNull @Size(min = MIN_FILE_BYTES, max = MAX_FILE_BYTES) byte[] content
    ) {
        PutObjectRequest.Builder request = PutObjectRequest.builder()
                .bucket(properties.s3().bucket())
                .key(key)
                .contentType(checked.contentType());
        if (checked.visibility() == FileVisibility.PUBLIC) {
            request.cacheControl(PUBLIC_CACHE_CONTROL);
        }
        s3Client.putObject(request.build(), RequestBody.fromBytes(content));
    }

    /**
     * Deletes the object under {@code key}; deleting a missing object succeeds, as S3 does.
     *
     * @param key the object key
     * @throws software.amazon.awssdk.core.exception.SdkException when S3 cannot be reached or refuses the delete
     */
    public void delete(@NotBlank String key) {
        DeleteObjectRequest request = DeleteObjectRequest.builder()
                .bucket(properties.s3().bucket())
                .key(key)
                .build();
        s3Client.deleteObject(request);
    }

    /**
     * Returns the permanent link to the public object under {@code key}: the public base URL, then the key.
     *
     * @param key the object key, under the {@code public/} prefix
     * @return the link, which never expires
     */
    public FileUrlResult publicUrl(@NotBlank String key) {
        return new FileUrlResult(String.format(PUBLIC_URL_FORMAT, publicUrlBase, key), null);
    }

    /**
     * Signs a download link to the object under {@code key}, valid for {@code crateo.storage.s3.presign-ttl}; signing
     * makes no network call.
     *
     * @param key the object key
     * @return the link and when it expires
     */
    public FileUrlResult presignGet(@NotBlank String key) {
        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(properties.s3().presignTtl())
                .getObjectRequest(getRequest -> getRequest.bucket(properties.s3().bucket()).key(key))
                .build();
        PresignedGetObjectRequest presigned = s3Presigner.presignGetObject(presignRequest);
        return new FileUrlResult(presigned.url().toString(), presigned.expiration());
    }
}
