package com.crateo.customer.core.entity;

import static com.crateo.customer.core.constant.BusinessConstants.COLUMN_TIN;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_TIN_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.COLUMN_ADDRESS;
import static com.crateo.customer.core.constant.SupplierConstants.COLUMN_EMAIL;
import static com.crateo.customer.core.constant.SupplierConstants.COLUMN_NOTES;
import static com.crateo.customer.core.constant.SupplierConstants.COLUMN_PHONE;
import static com.crateo.customer.core.constant.SupplierConstants.FIELD_DETAILS;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_ADDRESS_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_NOTES_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_PHONE_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_SUPPLIER_NAME_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.TABLE_SUPPLIER;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ACTIVE;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_NAME;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_UPDATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;

import com.crateo.customer.core.model.SupplierDetails;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A business a distributor buys from, mapped to {@code supplier}. The name is unique in the business ignoring case and
 * accents, through the column's collation and a unique index.
 */
@Entity
@Table(name = TABLE_SUPPLIER)
public class Supplier extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @TenantId
    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    @Column(name = COLUMN_NAME, nullable = false, length = MAX_SUPPLIER_NAME_LENGTH)
    private String name;

    @Column(name = COLUMN_PHONE, length = MAX_PHONE_LENGTH)
    private @Nullable String phone;

    @Column(name = COLUMN_EMAIL, length = MAX_EMAIL_LENGTH)
    private @Nullable String email;

    @Column(name = COLUMN_ADDRESS, length = MAX_ADDRESS_LENGTH)
    private @Nullable String address;

    @Column(name = COLUMN_TIN, length = MAX_TIN_LENGTH)
    private @Nullable String tin;

    @Column(name = COLUMN_NOTES, length = MAX_NOTES_LENGTH)
    private @Nullable String notes;

    @Column(name = COLUMN_ACTIVE, nullable = false)
    private boolean active;

    @Column(name = COLUMN_CREATED_BY, nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = COLUMN_CREATED_AT, nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = COLUMN_UPDATED_AT, nullable = false)
    private Instant updatedAt;

    @Column(name = COLUMN_UPDATED_BY)
    private @Nullable UUID updatedBy;

    @Version
    @Column(name = COLUMN_VERSION, nullable = false)
    private long version;

    /**
     * Required by JPA.
     */
    protected Supplier() {
    }

    /**
     * Creates an active supplier.
     *
     * @param id         the primary key (UUIDv7)
     * @param now        the creation time
     * @param createdBy  the user creating it
     * @param businessId the business, the tenant
     * @param details    the supplier's details, already normalized
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public Supplier(
            @NotNull UUID id,
            @NotNull Instant now,
            @NotNull UUID createdBy,
            @NotNull UUID businessId,
            @NotNull SupplierDetails details
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(now, FIELD_NOW);
        Guards.requireNonNull(createdBy, FIELD_CREATED_BY);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(details, FIELD_DETAILS);
        this.id = id;
        this.businessId = businessId;
        this.active = true;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
        this.name = details.name();
        copyDetails(details);
    }

    /**
     * Replaces the supplier's details; the version moves on when the change is flushed.
     *
     * @param details   the new details, already normalized
     * @param updatedBy the user making the change
     * @param now       the change time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public void changeDetails(@NotNull SupplierDetails details, @NotNull UUID updatedBy, @NotNull Instant now) {
        Guards.requireNonNull(details, FIELD_DETAILS);
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
        Guards.requireNonNull(now, FIELD_NOW);
        this.name = details.name();
        copyDetails(details);
        this.updatedBy = updatedBy;
        this.updatedAt = now;
    }

    /**
     * Deactivates or reactivates the supplier; the version moves on when the change is flushed.
     *
     * @param active    whether new documents may name the supplier from now on
     * @param updatedBy the user making the change
     * @param now       the change time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code updatedBy} or {@code now} is null
     */
    public void changeActive(boolean active, @NotNull UUID updatedBy, @NotNull Instant now) {
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
        Guards.requireNonNull(now, FIELD_NOW);
        this.active = active;
        this.updatedBy = updatedBy;
        this.updatedAt = now;
    }

    /**
     * Copies the optional details of {@code details}; {@code name} is set by the caller.
     *
     * @param details the details
     */
    private void copyDetails(SupplierDetails details) {
        this.phone = details.phone();
        this.email = details.email();
        this.address = details.address();
        this.tin = details.tin();
        this.notes = details.notes();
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
     * Returns the supplier's name.
     *
     * @return the {@code name}
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the supplier's phone number.
     *
     * @return the {@code phone}, or {@code null} if none was given
     */
    public @Nullable String getPhone() {
        return phone;
    }

    /**
     * Returns the supplier's email address.
     *
     * @return the {@code email}, or {@code null} if none was given
     */
    public @Nullable String getEmail() {
        return email;
    }

    /**
     * Returns the supplier's address.
     *
     * @return the {@code address}, or {@code null} if none was given
     */
    public @Nullable String getAddress() {
        return address;
    }

    /**
     * Returns the supplier's tax identification number.
     *
     * @return the {@code tin}, or {@code null} if none was given
     */
    public @Nullable String getTin() {
        return tin;
    }

    /**
     * Returns the notes about the supplier.
     *
     * @return the {@code notes}, or {@code null} if none were given
     */
    public @Nullable String getNotes() {
        return notes;
    }

    /**
     * Returns whether new documents may name the supplier.
     *
     * @return {@code active}
     */
    public boolean isActive() {
        return active;
    }

    /**
     * Returns the user who created the supplier.
     *
     * @return the {@code createdBy}
     */
    public UUID getCreatedBy() {
        return createdBy;
    }

    /**
     * Returns when the supplier was created.
     *
     * @return the {@code createdAt}
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns when the supplier was last changed.
     *
     * @return the {@code updatedAt}
     */
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /**
     * Returns the user who last changed the supplier, {@code null} until then.
     *
     * @return the {@code updatedBy}
     */
    public @Nullable UUID getUpdatedBy() {
        return updatedBy;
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
