package com.crateo.auth.core.entity;

import static com.crateo.auth.core.constant.session.TokenConstants.COLUMN_FAMILY_ID;
import static com.crateo.auth.core.constant.session.TokenConstants.COLUMN_ROTATED_AT;
import static com.crateo.auth.core.constant.session.TokenConstants.FIELD_FAMILY_ID;
import static com.crateo.auth.core.constant.session.TokenConstants.FIELD_GRACE;
import static com.crateo.auth.core.constant.session.TokenConstants.TABLE_REFRESH_TOKEN;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_EXPIRES_AT;
import static com.crateo.platform.contracts.Constants.FIELD_TOKEN_HASH;
import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;
import static com.crateo.platform.contracts.Constants.SHA_256_BYTES;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_EXPIRES_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_REVOKED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_TOKEN_HASH;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_USER_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;

import com.crateo.auth.core.model.session.TokenOwner;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.TenantId;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * One refresh token, mapped to {@code refresh_token}. Only its SHA-256 hash is stored, never the token. Each token is
 * used once: using it marks it rotated and issues the next token in the same family.
 */
@Entity
@Table(name = TABLE_REFRESH_TOKEN)
public class RefreshToken extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @Column(name = COLUMN_FAMILY_ID, nullable = false, updatable = false)
    private UUID familyId;

    @Column(name = COLUMN_USER_ID, nullable = false, updatable = false)
    private UUID userId;

    @TenantId
    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = COLUMN_TOKEN_HASH, nullable = false, updatable = false, length = SHA_256_BYTES)
    private byte[] tokenHash;

    @Column(name = COLUMN_CREATED_AT, nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = COLUMN_EXPIRES_AT, nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = COLUMN_ROTATED_AT)
    private @Nullable Instant rotatedAt;

    @Column(name = COLUMN_REVOKED_AT)
    private @Nullable Instant revokedAt;

    /**
     * Required by JPA.
     */
    protected RefreshToken() {
    }

    @Override
    public @NonNull UUID getId() {
        return id;
    }

    /**
     * Creates a token row, unused and not revoked.
     *
     * @param id         the primary key (UUIDv7)
     * @param familyId   the family: a new ID at sign-in, the previous token's at rotation
     * @param userId     the user
     * @param businessId the business the session is for
     * @param tokenHash  the token's SHA-256
     * @param now        the creation time
     * @param expiresAt  when the token stops being accepted
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public RefreshToken(@NotNull UUID id, @NotNull UUID familyId, @NotNull UUID userId, @NotNull UUID businessId,
                        byte @NotNull [] tokenHash, @NotNull Instant now, @NotNull Instant expiresAt) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(familyId, FIELD_FAMILY_ID);
        Guards.requireNonNull(userId, FIELD_USER_ID);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(tokenHash, FIELD_TOKEN_HASH);
        Guards.requireNonNull(now, FIELD_NOW);
        Guards.requireNonNull(expiresAt, FIELD_EXPIRES_AT);
        this.id = id;
        this.familyId = familyId;
        this.userId = userId;
        this.businessId = businessId;
        this.tokenHash = tokenHash.clone();
        this.createdAt = now;
        this.expiresAt = expiresAt;
    }

    /**
     * Returns the family.
     *
     * @return the {@code familyId}
     */
    public UUID getFamilyId() {
        return familyId;
    }

    /**
     * Returns who and which business the token is for.
     *
     * @return the owner
     */
    public TokenOwner owner() {
        return new TokenOwner(userId, businessId);
    }

    /**
     * Tells whether the family was revoked.
     *
     * @return {@code true} once revoked
     */
    public boolean isRevoked() {
        return Objects.nonNull(revokedAt);
    }

    /**
     * Tells whether the token was already exchanged for the next one.
     *
     * @return {@code true} once rotated
     */
    public boolean isRotated() {
        return Objects.nonNull(rotatedAt);
    }

    /**
     * Tells whether the token has expired at {@code now}.
     *
     * @param now the current time
     * @return {@code true} from {@code expiresAt} on
     */
    public boolean isExpiredAt(@NotNull Instant now) {
        Guards.requireNonNull(now, FIELD_NOW);
        return !now.isBefore(expiresAt);
    }

    /**
     * Tells whether the token was rotated no longer than {@code grace} before {@code now}: a client retry rather than
     * theft.
     *
     * @param grace the grace period
     * @param now   the current time
     * @return {@code true} when rotated within the grace period
     */
    public boolean wasRotatedWithin(@NotNull Duration grace, @NotNull Instant now) {
        Guards.requireNonNull(grace, FIELD_GRACE);
        Guards.requireNonNull(now, FIELD_NOW);
        Instant rotated = rotatedAt;
        return Objects.nonNull(rotated) && !now.isAfter(rotated.plus(grace));
    }

    /**
     * Marks the token used, as it is exchanged for the next one.
     *
     * @param now the current time
     */
    public void markRotated(@NotNull Instant now) {
        Guards.requireNonNull(now, FIELD_NOW);
        this.rotatedAt = now;
    }

    /**
     * Returns the token's owner.
     *
     * @return the {@code userId}
     */
    public UUID getUserId() {
        return userId;
    }

    /**
     * Returns the business, the tenant.
     *
     * @return the {@code businessId}
     */
    public UUID getBusinessId() {
        return businessId;
    }

    /**
     * Returns a copy of the token's SHA-256, so the stored hash cannot be changed through it.
     *
     * @return a copy of the {@code tokenHash}
     */
    public byte[] getTokenHash() {
        return tokenHash.clone();
    }

    /**
     * Returns when the token was issued.
     *
     * @return the {@code createdAt}
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns when the token stops being accepted.
     *
     * @return the {@code expiresAt}
     */
    public Instant getExpiresAt() {
        return expiresAt;
    }

    /**
     * Returns when the token was exchanged for the next one.
     *
     * @return the {@code rotatedAt}, or {@code null} while it is unused
     */
    public @Nullable Instant getRotatedAt() {
        return rotatedAt;
    }

    /**
     * Returns when the token's family was revoked.
     *
     * @return the {@code revokedAt}, or {@code null} while it is not revoked
     */
    public @Nullable Instant getRevokedAt() {
        return revokedAt;
    }
}
