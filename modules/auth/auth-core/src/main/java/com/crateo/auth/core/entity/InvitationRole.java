package com.crateo.auth.core.entity;

import static com.crateo.auth.core.constant.invite.InviteConstants.COLUMN_INVITATION_ID;
import static com.crateo.auth.core.constant.invite.InviteConstants.FIELD_INVITATION_ID;
import static com.crateo.auth.core.constant.invite.InviteConstants.TABLE_INVITATION_ROLE;
import static com.crateo.auth.core.constant.user.UserConstants.COLUMN_LOCATION_ID;
import static com.crateo.auth.core.constant.user.UserConstants.COLUMN_ROLE;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.ENUM_COLUMN_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.security.SecurityConstants.FIELD_ROLE;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.NonNull;

/**
 * A role an invite gives at one location, or at every location ({@code UserConstants.ALL_LOCATIONS_ID}), mapped to
 * {@code invitation_role}. The role is stored as the {@code Role} name.
 */
@Entity
@Table(name = TABLE_INVITATION_ROLE)
public class InvitationRole extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @Column(name = COLUMN_INVITATION_ID, nullable = false, updatable = false)
    private UUID invitationId;

    @TenantId
    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    @Column(name = COLUMN_LOCATION_ID, nullable = false, updatable = false)
    private UUID locationId;

    @Column(name = COLUMN_ROLE, nullable = false, updatable = false, length = ENUM_COLUMN_LENGTH)
    private String role;

    /**
     * Required by JPA.
     */
    protected InvitationRole() {
    }

    /**
     * Creates a role of invite {@code invitationId}.
     *
     * @param id           the primary key (UUIDv7)
     * @param role         the role given there
     * @param businessId   the invite's business
     * @param locationId   the location, or {@code UserConstants.ALL_LOCATIONS_ID} for every location
     * @param invitationId the invite it belongs to
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public InvitationRole(
            @NotNull UUID id,
            @NotNull Role role,
            @NotNull UUID businessId,
            @NotNull UUID locationId,
            @NotNull UUID invitationId
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(role, FIELD_ROLE);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(locationId, FIELD_LOCATION_ID);
        Guards.requireNonNull(invitationId, FIELD_INVITATION_ID);
        this.id = id;
        this.invitationId = invitationId;
        this.businessId = businessId;
        this.locationId = locationId;
        this.role = role.name();
    }

    @Override
    public @NonNull UUID getId() {
        return id;
    }

    /**
     * Returns the invite this role belongs to.
     *
     * @return the {@code invitationId}
     */
    public UUID getInvitationId() {
        return invitationId;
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
     * Returns the location the role applies to.
     *
     * @return the {@code locationId}
     */
    public UUID getLocationId() {
        return locationId;
    }

    /**
     * Returns the role.
     *
     * @return the {@code role} as a {@code Role}
     */
    public Role getRole() {
        return Role.valueOf(role);
    }
}
