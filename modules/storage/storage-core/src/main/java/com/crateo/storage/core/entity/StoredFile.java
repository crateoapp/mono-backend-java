package com.crateo.storage.core.entity;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_PURPOSE;
import static com.crateo.platform.contracts.Constants.SHA_256_BYTES;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_PURPOSE;
import static com.crateo.platform.core.persistence.PersistenceConstants.ENUM_COLUMN_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static com.crateo.storage.api.StorageApiConstants.FIELD_CONTENT_TYPE;
import static com.crateo.storage.api.StorageApiConstants.FIELD_SIZE_BYTES;
import static com.crateo.storage.api.StorageApiConstants.MIN_FILE_BYTES;
import static com.crateo.storage.core.constant.FileConstants.COLUMN_CONTENT_TYPE;
import static com.crateo.storage.core.constant.FileConstants.COLUMN_DELETED_AT;
import static com.crateo.storage.core.constant.FileConstants.COLUMN_SHA256;
import static com.crateo.storage.core.constant.FileConstants.COLUMN_SIZE_BYTES;
import static com.crateo.storage.core.constant.FileConstants.FIELD_SHA256;
import static com.crateo.storage.core.constant.FileConstants.MAX_CONTENT_TYPE_LENGTH;
import static com.crateo.storage.core.constant.FileConstants.TABLE_STORED_FILE;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import com.crateo.storage.api.enums.FilePurpose;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.TenantId;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A file a business stored in S3, under the key {@code <visibility prefix>/<businessId>/<id>}. Deleting marks
 * {@code deletedAt}, so the record stays attributable after the object is gone.
 */
@Entity
@Table(name = TABLE_STORED_FILE)
public class StoredFile extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @TenantId
    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    @Column(name = COLUMN_PURPOSE, nullable = false, updatable = false, length = ENUM_COLUMN_LENGTH)
    private String purpose;

    @Column(name = COLUMN_CONTENT_TYPE, nullable = false, updatable = false, length = MAX_CONTENT_TYPE_LENGTH)
    private String contentType;

    @Column(name = COLUMN_SIZE_BYTES, nullable = false, updatable = false)
    private long sizeBytes;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = COLUMN_SHA256, nullable = false, updatable = false, length = SHA_256_BYTES)
    private byte[] sha256;

    @Column(name = COLUMN_CREATED_BY, nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = COLUMN_CREATED_AT, nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = COLUMN_DELETED_AT)
    private @Nullable Instant deletedAt;

    /**
     * For JPA only.
     */
    protected StoredFile() {
    }

    /**
     * Creates the record of a file just stored.
     *
     * @param id          the primary key (UUIDv7), also the last part of the object key
     * @param now         the creation time
     * @param createdBy   the user who stored it
     * @param businessId  the business, the tenant
     * @param purpose     what the file is for
     * @param contentType the type read from its bytes
     * @param sizeBytes   its size
     * @param sha256      the SHA-256 of its bytes
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when an argument is null, {@code contentType} is
     *                         blank or too long, {@code sizeBytes} is below {@code MIN_FILE_BYTES}, or
     *                         {@code sha256} is not {@code SHA_256_BYTES} long
     */
    public StoredFile(
            @NotNull UUID id,
            @NotNull Instant now,
            @NotNull UUID createdBy,
            @NotNull UUID businessId,
            @NotNull FilePurpose purpose,
            @NotBlank @Size(max = MAX_CONTENT_TYPE_LENGTH) String contentType,
            @Min(MIN_FILE_BYTES) long sizeBytes,
            @NotNull @Size(min = SHA_256_BYTES, max = SHA_256_BYTES) byte[] sha256
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(now, FIELD_NOW);
        Guards.requireNonNull(createdBy, FIELD_CREATED_BY);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(purpose, FIELD_PURPOSE);
        Guards.requireNotBlank(contentType, FIELD_CONTENT_TYPE);
        Guards.requireMaxLength(contentType, MAX_CONTENT_TYPE_LENGTH, FIELD_CONTENT_TYPE);
        Guards.requireAtLeast(sizeBytes, MIN_FILE_BYTES, FIELD_SIZE_BYTES);
        Guards.requireNonNull(sha256, FIELD_SHA256);
        Guards.requireBetween(sha256.length, SHA_256_BYTES, SHA_256_BYTES, FIELD_SHA256);
        this.id = id;
        this.businessId = businessId;
        this.purpose = purpose.name();
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.sha256 = sha256.clone();
        this.createdBy = createdBy;
        this.createdAt = now;
    }

    @Override
    public @NonNull UUID getId() {
        return id;
    }

    /**
     * Returns the business that owns the file.
     *
     * @return the business ID
     */
    public UUID getBusinessId() {
        return businessId;
    }

    /**
     * Returns what the file is for.
     *
     * @return the purpose
     */
    public FilePurpose getPurpose() {
        return FilePurpose.valueOf(purpose);
    }

    /**
     * Returns the type read from the file's bytes.
     *
     * @return the content type, e.g. {@code image/png}
     */
    public String getContentType() {
        return contentType;
    }

    /**
     * Returns the file's size.
     *
     * @return the size in bytes
     */
    public long getSizeBytes() {
        return sizeBytes;
    }

    /**
     * Returns a copy of the SHA-256 of the file's bytes.
     *
     * @return the digest
     */
    public byte[] getSha256() {
        return sha256.clone();
    }

    /**
     * Returns the user who stored the file.
     *
     * @return the user ID
     */
    public UUID getCreatedBy() {
        return createdBy;
    }

    /**
     * Returns when the file was stored.
     *
     * @return the creation time
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns when the file was deleted.
     *
     * @return the deletion time, or {@code null} while the file is kept
     */
    public @Nullable Instant getDeletedAt() {
        return deletedAt;
    }
}
