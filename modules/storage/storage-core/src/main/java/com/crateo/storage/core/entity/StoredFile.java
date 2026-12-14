package com.crateo.storage.core.entity;

import static com.crateo.platform.contracts.Constants.SHA_256_BYTES;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_PURPOSE;
import static com.crateo.platform.core.persistence.PersistenceConstants.ENUM_COLUMN_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static com.crateo.storage.api.StorageApiConstants.FIELD_CONTENT_TYPE;
import static com.crateo.storage.core.constant.FileConstants.COLUMN_CONTENT_TYPE;
import static com.crateo.storage.core.constant.FileConstants.COLUMN_DELETED_AT;
import static com.crateo.storage.core.constant.FileConstants.COLUMN_SHA256;
import static com.crateo.storage.core.constant.FileConstants.COLUMN_SIZE_BYTES;
import static com.crateo.storage.core.constant.FileConstants.FIELD_FILE_RECORD;
import static com.crateo.storage.core.constant.FileConstants.FIELD_SHA256;
import static com.crateo.storage.core.constant.FileConstants.MAX_CONTENT_TYPE_LENGTH;
import static com.crateo.storage.core.constant.FileConstants.TABLE_STORED_FILE;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import com.crateo.storage.api.dto.command.StoreFileCommand;
import com.crateo.storage.api.enums.FilePurpose;
import com.crateo.storage.core.model.FileRecord;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.HexFormat;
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
     * Creates the record of the file in {@code fileRecord}: its ID and type, its command's business, purpose, user
     * and size, and its fingerprint's digest.
     *
     * @param fileRecord the file just stored
     * @param now        the creation time
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when an argument is null, the content type is
     *                         longer than {@code MAX_CONTENT_TYPE_LENGTH}, or the digest is not {@code SHA_256_BYTES}
     *                         long
     */
    public StoredFile(@NotNull @Valid FileRecord fileRecord, @NotNull Instant now) {
        Guards.requireNonNull(fileRecord, FIELD_FILE_RECORD);
        Guards.requireNonNull(now, FIELD_NOW);
        Guards.requireMaxLength(fileRecord.contentType(), MAX_CONTENT_TYPE_LENGTH, FIELD_CONTENT_TYPE);
        byte[] digest = HexFormat.of().parseHex(fileRecord.fingerprint().sha256Hex());
        Guards.requireBetween(digest.length, SHA_256_BYTES, SHA_256_BYTES, FIELD_SHA256);
        StoreFileCommand command = fileRecord.command();
        this.id = fileRecord.fileId();
        this.businessId = command.businessId();
        this.purpose = command.purpose().name();
        this.contentType = fileRecord.contentType();
        this.sizeBytes = command.content().length;
        this.sha256 = digest;
        this.createdBy = command.storedBy();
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
