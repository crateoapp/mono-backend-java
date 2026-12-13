package com.crateo.auth.core.entity;

import static com.crateo.auth.core.constant.user.UserConstants.COLUMN_AUTH_VERSION;
import static com.crateo.auth.core.constant.user.UserConstants.COLUMN_EMAIL;
import static com.crateo.auth.core.constant.user.UserConstants.COLUMN_EMAIL_VERIFIED_AT;
import static com.crateo.auth.core.constant.user.UserConstants.COLUMN_FIRST_NAME;
import static com.crateo.auth.core.constant.user.UserConstants.COLUMN_LAST_NAME;
import static com.crateo.auth.core.constant.user.UserConstants.COLUMN_OTHER_NAMES;
import static com.crateo.auth.core.constant.user.UserConstants.COLUMN_PASSWORD_HASH;
import static com.crateo.auth.core.constant.user.UserConstants.FIELD_IDENTITY;
import static com.crateo.auth.core.constant.user.UserConstants.FIELD_PASSWORD_HASH;
import static com.crateo.auth.core.constant.user.UserConstants.MAX_LAST_NAME_LENGTH;
import static com.crateo.auth.core.constant.user.UserConstants.MAX_OTHER_NAMES_LENGTH;
import static com.crateo.auth.core.constant.user.UserConstants.TABLE_APP_USER;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_UPDATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static com.crateo.verification.api.VerificationApiConstants.MAX_FIRST_NAME_LENGTH;

import com.crateo.auth.core.model.user.UserIdentity;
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
import org.jspecify.annotations.Nullable;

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

    @Column(name = COLUMN_FIRST_NAME, nullable = false, length = MAX_FIRST_NAME_LENGTH)
    private String firstName;

    @Column(name = COLUMN_LAST_NAME, nullable = false, length = MAX_LAST_NAME_LENGTH)
    private String lastName;

    @Column(name = COLUMN_OTHER_NAMES, length = MAX_OTHER_NAMES_LENGTH)
    private @Nullable String otherNames;

    @Column(name = COLUMN_EMAIL_VERIFIED_AT)
    private @Nullable Instant emailVerifiedAt;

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
     * Creates a user at authorization version zero, with an email not yet verified. {@code identity} checked its own
     * parts when it was built.
     *
     * @param id           the primary key (UUIDv7)
     * @param identity     the names and normalised email
     * @param passwordHash the hash from {@code PasswordEncoderService.hash}, never the password itself
     * @param now          the creation time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null or {@code passwordHash} is blank
     */
    public AppUser(
            @NotNull UUID id,
            @NotNull Instant now,
            @NotNull UserIdentity identity,
            @NotBlank String passwordHash
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(now, FIELD_NOW);
        Guards.requireNonNull(identity, FIELD_IDENTITY);
        Guards.requireNotBlank(passwordHash, FIELD_PASSWORD_HASH);
        this.id = id;
        this.email = identity.email();
        this.passwordHash = passwordHash;
        this.firstName = identity.firstName();
        this.lastName = identity.lastName();
        this.otherNames = identity.otherNames();
        this.createdAt = now;
        this.updatedAt = now;
    }

    /**
     * Marks the email verified at {@code now}, for a user created from a link that proved they own it.
     *
     * @param now when the email was verified
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code now} is null
     */
    public void markEmailVerified(@NotNull Instant now) {
        Guards.requireNonNull(now, FIELD_NOW);
        this.emailVerifiedAt = now;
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
     * Returns the first name.
     *
     * @return the {@code firstName}
     */
    public String getFirstName() {
        return firstName;
    }

    /**
     * Returns the last name.
     *
     * @return the {@code lastName}
     */
    public String getLastName() {
        return lastName;
    }

    /**
     * Returns the middle names.
     *
     * @return the {@code otherNames}, or {@code null} when none were given
     */
    public @Nullable String getOtherNames() {
        return otherNames;
    }

    /**
     * Returns when the user proved they own the email.
     *
     * @return the {@code emailVerifiedAt}, or {@code null} while it is unverified
     */
    public @Nullable Instant getEmailVerifiedAt() {
        return emailVerifiedAt;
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
