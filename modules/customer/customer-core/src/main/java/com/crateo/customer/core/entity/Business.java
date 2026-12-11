package com.crateo.customer.core.entity;

import static com.crateo.customer.api.CustomerApiConstants.MAX_BUSINESS_NAME_LENGTH;
import static com.crateo.customer.core.constant.BusinessConstants.COLUMN_CURRENCY;
import static com.crateo.customer.core.constant.BusinessConstants.COLUMN_NAME;
import static com.crateo.customer.core.constant.BusinessConstants.CURRENCY_CODE_LENGTH;
import static com.crateo.customer.core.constant.BusinessConstants.TABLE_BUSINESS;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.money.MoneyConstants.FIELD_CURRENCY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_BY;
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
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * A business, the tenant, mapped to {@code business}. Its {@code id} is the {@code business_id} of every tenant row,
 * so it has no {@code @TenantId} of its own: it is read by {@code id}. The currency is stored as its ISO 4217 code.
 */
@Entity
@Table(name = TABLE_BUSINESS)
public class Business extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @Column(name = COLUMN_NAME, nullable = false, length = MAX_BUSINESS_NAME_LENGTH)
    private String name;

    @Column(name = COLUMN_CURRENCY, nullable = false, length = CURRENCY_CODE_LENGTH)
    private String currency;

    @Column(name = COLUMN_CREATED_BY, nullable = false, updatable = false)
    private UUID createdBy;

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
    protected Business() {
    }

    /**
     * Creates a business.
     *
     * @param id        the primary key, the tenant's {@code business_id} (UUIDv7)
     * @param now       the creation time
     * @param createdBy the user creating it
     * @param currency  the business's currency
     * @param name      the business name, already trimmed
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null, or {@code name} is blank or
     *                                                             longer than {@code MAX_BUSINESS_NAME_LENGTH}
     */
    public Business(
            @NotNull UUID id,
            @NotNull Instant now,
            @NotNull UUID createdBy,
            @NotNull Currency currency,
            @NotBlank @Size(max = MAX_BUSINESS_NAME_LENGTH) String name
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireMaxLength(name, MAX_BUSINESS_NAME_LENGTH, FIELD_NAME);
        Guards.requireNonNull(currency, FIELD_CURRENCY);
        Guards.requireNonNull(createdBy, FIELD_CREATED_BY);
        Guards.requireNonNull(now, FIELD_NOW);
        this.id = id;
        this.name = name;
        this.currency = currency.getCurrencyCode();
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    @Override
    public @NonNull UUID getId() {
        return id;
    }

    /**
     * Returns the business name.
     *
     * @return the {@code name}
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the business's currency.
     *
     * @return the {@code currency} as a {@code Currency}
     */
    public Currency getCurrency() {
        return Currency.getInstance(currency);
    }

    /**
     * Returns the user who created the business.
     *
     * @return the {@code createdBy}
     */
    public UUID getCreatedBy() {
        return createdBy;
    }

    /**
     * Returns when the business was created.
     *
     * @return the {@code createdAt}
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns when the business was last changed.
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
