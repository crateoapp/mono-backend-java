package com.crateo.auth.core.entity;

import static com.crateo.auth.core.constant.UserConstants.COLUMN_AUTH_VERSION;
import static com.crateo.auth.core.constant.UserConstants.COLUMN_EMAIL;
import static com.crateo.auth.core.constant.UserConstants.COLUMN_PASSWORD_HASH;
import static com.crateo.auth.core.constant.UserConstants.FIELD_EMAIL;
import static com.crateo.auth.core.constant.UserConstants.FIELD_PASSWORD_HASH;
import static com.crateo.auth.core.constant.UserConstants.TABLE_APP_USER;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_UPDATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * A person's sign-in identity, mapped to {@code app_user}. Global rather than per business: a user reaches each
 * business through a {@code Membership}, so this entity has no tenant.
 */
@Entity
@Table(name = TABLE_APP_USER)
public class AppUser extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @Column(name = COLUMN_EMAIL, nullable = false, length = MAX_EMAIL_LENGTH)
    private String email;

    @Column(name = COLUMN_PASSWORD_HASH, nullable = false)
    private String passwordHash;

    @Column(name = COLUMN_AUTH_VERSION, nullable = false)
    private long authVersion;

    @Column(name = COLUMN_CREATED_AT, nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = COLUMN_UPDATED_AT, nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = COLUMN_VERSION, nullable = false)
    private long version;

    /**
     * Required by JPA.
     */
    protected AppUser() {
    }

    /**
     * Creates a user at authorization version zero.
     *
     * @param id           the primary key (UUIDv7)
     * @param email        the address, already normalised by {@code Emails.normalize}
     * @param passwordHash the hash from {@code PasswordEncoderService.hash}, never the password itself
     * @param now          the creation time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null or blank
     */
    public AppUser(@NotNull UUID id, @NotBlank String email, @NotBlank String passwordHash, @NotNull Instant now) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNotBlank(email, FIELD_EMAIL);
        Guards.requireNotBlank(passwordHash, FIELD_PASSWORD_HASH);
        Guards.requireNonNull(now, FIELD_NOW);
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.createdAt = now;
        this.updatedAt = now;
    }

    @Override
    public @NonNull UUID getId() {
        return id;
    }

    /**
     * Returns the stored password hash.
     *
     * @return the {@code passwordHash}
     */
    public String getPasswordHash() {
        return passwordHash;
    }

    /**
     * Returns the authorization version, the {@code av} claim of this user's access tokens.
     *
     * @return the {@code authVersion}
     */
    public long getAuthVersion() {
        return authVersion;
    }

    /**
     * Returns the sign-in email, as normalised by {@code Emails.normalize}.
     *
     * @return the {@code email}
     */
    public String getEmail() {
        return email;
    }

    /**
     * Returns when the user was created.
     *
     * @return the {@code createdAt}
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns when the user was last changed.
     *
     * @return the {@code updatedAt}
     */
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /**
     * Returns the optimistic-lock version.
     *
     * @return the {@code version}
     */
    public long getVersion() {
        return version;
    }
}
