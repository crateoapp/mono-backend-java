package com.crateo.auth.core.entity;

import static com.crateo.auth.core.constant.signup.SignUpConstants.COLUMN_BUSINESS_NAME;
import static com.crateo.auth.core.constant.signup.SignUpConstants.TABLE_SIGN_UP;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_NAME;
import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;
import static com.crateo.platform.contracts.Constants.MAX_BUSINESS_NAME_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ATTEMPTS;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_NEXT_ATTEMPT_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_STATUS;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_UPDATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_USER_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.ENUM_COLUMN_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;

import com.crateo.auth.core.enums.SignUpStatus;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * One owner sign-up and how far its saga has got, mapped to {@code sign_up}. A system table without a tenant: the
 * business doesn't exist yet when the row is written. Only created through this entity; every later change is a
 * conditional update on {@code SignUpRepo}, so two runs can never both move it on. No {@code @Version}: bulk updates
 * never bump it, and each one's {@code WHERE} already checks the row is as its run left it.
 */
@Entity
@Table(name = TABLE_SIGN_UP)
public class SignUp extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @Column(name = COLUMN_USER_ID, nullable = false, updatable = false)
    private UUID userId;

    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    @Column(name = COLUMN_BUSINESS_NAME, nullable = false, updatable = false, length = MAX_BUSINESS_NAME_LENGTH)
    private String businessName;

    @Column(name = COLUMN_STATUS, nullable = false, length = ENUM_COLUMN_LENGTH)
    private String status;

    @Column(name = COLUMN_ATTEMPTS, nullable = false)
    private int attempts;

    @Column(name = COLUMN_NEXT_ATTEMPT_AT, nullable = false)
    private Instant nextAttemptAt;

    @Column(name = COLUMN_CREATED_AT, nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = COLUMN_UPDATED_AT, nullable = false)
    private Instant updatedAt;

    /**
     * Required by JPA.
     */
    protected SignUp() {
    }

    /**
     * Creates a sign-up whose user was just created, due at once and not yet attempted.
     *
     * @param id           the primary key (UUIDv7), also every step's idempotency key
     * @param now          the creation time, and when the first run is due
     * @param userId       the new user
     * @param businessId   the ID the business will get (UUIDv7)
     * @param businessName the business name, trimmed
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null or {@code businessName} is blank
     */
    public SignUp(
            @NotNull UUID id,
            @NotNull Instant now,
            @NotNull UUID userId,
            @NotNull UUID businessId,
            @NotBlank String businessName
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(now, FIELD_NOW);
        Guards.requireNonNull(userId, FIELD_USER_ID);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNotBlank(businessName, FIELD_BUSINESS_NAME);
        this.id = id;
        this.userId = userId;
        this.businessId = businessId;
        this.businessName = businessName;
        this.status = SignUpStatus.USER_CREATED.name();
        this.nextAttemptAt = now;
        this.createdAt = now;
        this.updatedAt = now;
    }

    @Override
    public @NonNull UUID getId() {
        return id;
    }

    /**
     * Returns the new user.
     *
     * @return the {@code userId}
     */
    public UUID getUserId() {
        return userId;
    }

    /**
     * Returns the ID the business gets.
     *
     * @return the {@code businessId}
     */
    public UUID getBusinessId() {
        return businessId;
    }

    /**
     * Returns the business name.
     *
     * @return the {@code businessName}
     */
    public String getBusinessName() {
        return businessName;
    }

    /**
     * Returns the last step done.
     *
     * @return the {@code status}
     */
    public SignUpStatus getStatus() {
        return SignUpStatus.valueOf(status);
    }

    /**
     * Returns the runs claimed so far.
     *
     * @return the {@code attempts}
     */
    public int getAttempts() {
        return attempts;
    }

    /**
     * Returns when the sign-up is next due, or when the current run's lease ends.
     *
     * @return the {@code nextAttemptAt}
     */
    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    /**
     * Returns when the sign-up was created.
     *
     * @return the {@code createdAt}
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns when the sign-up was last changed.
     *
     * @return the {@code updatedAt}
     */
    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
