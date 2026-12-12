package com.crateo.verification.core.entity;

import static com.crateo.platform.contracts.Constants.FIELD_EXPIRES_AT;
import static com.crateo.platform.contracts.Constants.FIELD_TOKEN_HASH;
import static com.crateo.platform.contracts.Constants.SHA_256_BYTES;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_EXPIRES_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_REVOKED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_TOKEN_HASH;
import static com.crateo.platform.core.persistence.PersistenceConstants.ENUM_COLUMN_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_PURPOSE;
import static com.crateo.verification.core.constant.ChallengeConstants.COLUMN_CONSUMED_AT;
import static com.crateo.verification.core.constant.ChallengeConstants.COLUMN_PURPOSE;
import static com.crateo.verification.core.constant.ChallengeConstants.COLUMN_SUBJECT_ID;
import static com.crateo.verification.core.constant.ChallengeConstants.FIELD_SUBJECT_ID;
import static com.crateo.verification.core.constant.ChallengeConstants.TABLE_VERIFICATION_CHALLENGE;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import com.crateo.verification.api.enums.VerificationPurpose;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * One verification token, mapped to {@code verification_challenge}: a system table, since a token belongs to a
 * subject (a user, or an invite for {@code INVITE}) rather than a business. Only the token's SHA-256 is stored, never
 * the token. The purpose is stored as its enum name.
 *
 * <p>Created open; it is closed once, by a conditional update in {@code VerificationChallengeRepo}: used
 * ({@code consumed_at}) or replaced by a newer token ({@code revoked_at}). It also stops working at
 * {@code expires_at}. The conditions in those updates guard every change, so the row needs no {@code @Version}.
 */
@Entity
@Table(name = TABLE_VERIFICATION_CHALLENGE)
public class VerificationChallenge extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @Column(name = COLUMN_PURPOSE, nullable = false, updatable = false, length = ENUM_COLUMN_LENGTH)
    private String purpose;

    @Column(name = COLUMN_SUBJECT_ID, nullable = false, updatable = false)
    private UUID subjectId;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = COLUMN_TOKEN_HASH, nullable = false, updatable = false, length = SHA_256_BYTES)
    private byte[] tokenHash;

    @Column(name = COLUMN_EXPIRES_AT, nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = COLUMN_CONSUMED_AT)
    private @Nullable Instant consumedAt;

    @Column(name = COLUMN_REVOKED_AT)
    private @Nullable Instant revokedAt;

    @Column(name = COLUMN_CREATED_AT, nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * Required by JPA.
     */
    protected VerificationChallenge() {
    }

    /**
     * Creates an open challenge: not used, not replaced.
     *
     * @param id        the primary key (UUIDv7)
     * @param now       the creation time
     * @param subjectId who the token is for: a user, or an invite
     * @param expiresAt when the token stops working
     * @param tokenHash the token's SHA-256
     * @param purpose   what the token proves
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null, or {@code tokenHash} is not
     *                                                             {@code SHA_256_BYTES} long
     */
    public VerificationChallenge(
            @NotNull UUID id,
            @NotNull Instant now,
            @NotNull UUID subjectId,
            @NotNull Instant expiresAt,
            @NotNull @Size(min = SHA_256_BYTES, max = SHA_256_BYTES) byte[] tokenHash,
            @NotNull VerificationPurpose purpose
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(now, FIELD_NOW);
        Guards.requireNonNull(subjectId, FIELD_SUBJECT_ID);
        Guards.requireNonNull(expiresAt, FIELD_EXPIRES_AT);
        Guards.requireNonNull(tokenHash, FIELD_TOKEN_HASH);
        Guards.requireBetween(tokenHash.length, SHA_256_BYTES, SHA_256_BYTES, FIELD_TOKEN_HASH);
        Guards.requireNonNull(purpose, FIELD_PURPOSE);
        this.id = id;
        this.purpose = purpose.name();
        this.subjectId = subjectId;
        this.tokenHash = tokenHash.clone();
        this.expiresAt = expiresAt;
        this.createdAt = now;
    }

    @Override
    public @NonNull UUID getId() {
        return id;
    }

    /**
     * Returns what the token proves.
     *
     * @return the {@code purpose} as a {@code VerificationPurpose}
     */
    public VerificationPurpose getPurpose() {
        return VerificationPurpose.valueOf(purpose);
    }

    /**
     * Returns who the token is for: a user, or an invite.
     *
     * @return the {@code subjectId}
     */
    public UUID getSubjectId() {
        return subjectId;
    }

    /**
     * Returns the token's SHA-256.
     *
     * @return a copy of the {@code tokenHash}
     */
    public byte[] getTokenHash() {
        return tokenHash.clone();
    }

    /**
     * Returns when the token stops working.
     *
     * @return the {@code expiresAt}
     */
    public Instant getExpiresAt() {
        return expiresAt;
    }

    /**
     * Returns when the token was used.
     *
     * @return the {@code consumedAt}, or {@code null} while unused
     */
    public @Nullable Instant getConsumedAt() {
        return consumedAt;
    }

    /**
     * Returns when a newer token for the same subject and purpose replaced this one.
     *
     * @return the {@code revokedAt}, or {@code null} while not replaced
     */
    public @Nullable Instant getRevokedAt() {
        return revokedAt;
    }

    /**
     * Returns when the token was issued.
     *
     * @return the {@code createdAt}
     */
    public Instant getCreatedAt() {
        return createdAt;
    }
}
