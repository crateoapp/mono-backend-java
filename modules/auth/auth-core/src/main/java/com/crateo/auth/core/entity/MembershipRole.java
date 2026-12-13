package com.crateo.auth.core.entity;

import static com.crateo.auth.core.constant.user.UserConstants.COLUMN_LOCATION_ID;
import static com.crateo.auth.core.constant.user.UserConstants.COLUMN_MEMBERSHIP_ID;
import static com.crateo.auth.core.constant.user.UserConstants.COLUMN_ROLE;
import static com.crateo.auth.core.constant.user.UserConstants.FIELD_MEMBERSHIP_ID;
import static com.crateo.auth.core.constant.user.UserConstants.TABLE_MEMBERSHIP_ROLE;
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
 * The role a membership holds at one location, or at every location ({@code UserConstants.ALL_LOCATIONS_ID}), mapped
 * to {@code membership_role}. The role is stored as the {@code Role} name.
 */
@Entity
@Table(name = TABLE_MEMBERSHIP_ROLE)
public class MembershipRole extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @Column(name = COLUMN_MEMBERSHIP_ID, nullable = false, updatable = false)
    private UUID membershipId;

    @TenantId
    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    @Column(name = COLUMN_LOCATION_ID, nullable = false, updatable = false)
    private UUID locationId;

    @Column(name = COLUMN_ROLE, nullable = false, length = ENUM_COLUMN_LENGTH)
    private String role;

    /**
     * Required by JPA.
     */
    protected MembershipRole() {
    }

    @Override
    public @NonNull UUID getId() {
        return id;
    }

    /**
     * Creates a role, as system code does at sign-up.
     *
     * @param id           the primary key (UUIDv7)
     * @param membershipId the membership it belongs to
     * @param businessId   the membership's business
     * @param locationId   the location, or {@code UserConstants.ALL_LOCATIONS_ID} for every location
     * @param role         the role held there
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public MembershipRole(@NotNull UUID id, @NotNull UUID membershipId, @NotNull UUID businessId,
                          @NotNull UUID locationId, @NotNull Role role) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(membershipId, FIELD_MEMBERSHIP_ID);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(locationId, FIELD_LOCATION_ID);
        Guards.requireNonNull(role, FIELD_ROLE);
        this.id = id;
        this.membershipId = membershipId;
        this.businessId = businessId;
        this.locationId = locationId;
        this.role = role.name();
    }

    /**
     * Returns the role.
     *
     * @return the {@code role} as a {@code Role}
     */
    public Role getRole() {
        return Role.valueOf(role);
    }

    /**
     * Returns the membership this role belongs to.
     *
     * @return the {@code membershipId}
     */
    public UUID getMembershipId() {
        return membershipId;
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
}
