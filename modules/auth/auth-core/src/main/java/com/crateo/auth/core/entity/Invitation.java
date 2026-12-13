package com.crateo.auth.core.entity;

import static com.crateo.auth.core.constant.invite.InviteConstants.COLUMN_INVITED_BY;
import static com.crateo.auth.core.constant.invite.InviteConstants.FIELD_INVITED_BY;
import static com.crateo.auth.core.constant.invite.InviteConstants.TABLE_INVITATION;
import static com.crateo.auth.core.constant.user.UserConstants.COLUMN_EMAIL;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_STATUS;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_UPDATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.ENUM_COLUMN_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;

import com.crateo.auth.core.enums.InvitationStatus;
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
import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.NonNull;

/**
 * An invite to join a business, mapped to {@code invitation}. Its roles are {@code InvitationRole} rows; the status
 * is stored as the {@code InvitationStatus} name.
 */
@Entity
@Table(name = TABLE_INVITATION)
public class Invitation extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @TenantId
    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    @Column(name = COLUMN_EMAIL, nullable = false, updatable = false, length = MAX_EMAIL_LENGTH)
    private String email;

    @Column(name = COLUMN_INVITED_BY, nullable = false, updatable = false)
    private UUID invitedBy;

    @Column(name = COLUMN_STATUS, nullable = false, length = ENUM_COLUMN_LENGTH)
    private String status;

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
    protected Invitation() {
    }

    /**
     * Creates a pending invite of {@code email} to {@code businessId}, sent by {@code invitedBy}.
     *
     * @param id         the primary key (UUIDv7)
     * @param businessId the business
     * @param email      the invitee's normalised address
     * @param invitedBy  the inviting user
     * @param now        the creation time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an
     *                                                             argument is null or {@code email} is blank
     */
    public Invitation(
            @NotNull UUID id,
            @NotNull Instant now,
            @NotBlank String email,
            @NotNull UUID invitedBy,
            @NotNull UUID businessId
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(now, FIELD_NOW);
        Guards.requireNotBlank(email, FIELD_EMAIL);
        Guards.requireNonNull(invitedBy, FIELD_INVITED_BY);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        this.id = id;
        this.businessId = businessId;
        this.email = email;
        this.invitedBy = invitedBy;
        this.status = InvitationStatus.PENDING.name();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @Override
    public @NonNull UUID getId() {
        return id;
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
     * Returns the invitee's normalised address.
     *
     * @return the {@code email}
     */
    public String getEmail() {
        return email;
    }

    /**
     * Returns the inviting user.
     *
     * @return the {@code invitedBy}
     */
    public UUID getInvitedBy() {
        return invitedBy;
    }

    /**
     * Returns the status.
     *
     * @return the {@code status} as an {@code InvitationStatus}
     */
    public InvitationStatus getStatus() {
        return InvitationStatus.valueOf(status);
    }

    /**
     * Returns when the invite was created.
     *
     * @return the {@code createdAt}
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns when the invite was last changed.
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
