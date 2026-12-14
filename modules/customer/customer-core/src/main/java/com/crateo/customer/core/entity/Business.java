package com.crateo.customer.core.entity;

import static com.crateo.customer.core.constant.BusinessConstants.COLUMN_ADDRESS_LINE1;
import static com.crateo.customer.core.constant.BusinessConstants.COLUMN_ADDRESS_LINE2;
import static com.crateo.customer.core.constant.BusinessConstants.COLUMN_CITY;
import static com.crateo.customer.core.constant.BusinessConstants.COLUMN_COUNTRY_CODE;
import static com.crateo.customer.core.constant.BusinessConstants.COLUMN_INVOICE_PREFIX;
import static com.crateo.customer.core.constant.BusinessConstants.COLUMN_LEGAL_NAME;
import static com.crateo.customer.core.constant.BusinessConstants.COLUMN_LOGO_FILE_ID;
import static com.crateo.customer.core.constant.BusinessConstants.COLUMN_POSTAL_CODE;
import static com.crateo.customer.core.constant.BusinessConstants.COLUMN_REGION;
import static com.crateo.customer.core.constant.BusinessConstants.COLUMN_TIN;
import static com.crateo.customer.core.constant.BusinessConstants.COLUMN_VAT_REGISTERED;
import static com.crateo.customer.core.constant.BusinessConstants.COUNTRY_CODE_LENGTH;
import static com.crateo.customer.core.constant.BusinessConstants.DEFAULT_INVOICE_PREFIX;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_ADDRESS_LINE_LENGTH;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_CITY_LENGTH;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_INVOICE_PREFIX_LENGTH;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_LEGAL_NAME_LENGTH;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_POSTAL_CODE_LENGTH;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_REGION_LENGTH;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_TIN_LENGTH;
import static com.crateo.customer.core.constant.BusinessConstants.TABLE_BUSINESS;
import static com.crateo.platform.contracts.Constants.MAX_BUSINESS_NAME_LENGTH;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.money.MoneyConstants.CURRENCY_CODE_LENGTH;
import static com.crateo.platform.contracts.money.MoneyConstants.FIELD_CURRENCY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CURRENCY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_NAME;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_UPDATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_UPDATED_BY;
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
import org.jspecify.annotations.Nullable;

/**
 * A business, the tenant, mapped to {@code business}. Its {@code id} is the {@code business_id} of every tenant row,
 * so it has no {@code @TenantId} of its own: it is read by {@code id}. The currency is stored as its ISO 4217 code.
 * The settings and logo are written by {@code BusinessRepo.updateSettings} and {@code updateLogo}, so the entity has
 * no setters.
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

    @Column(name = COLUMN_LEGAL_NAME, length = MAX_LEGAL_NAME_LENGTH)
    private @Nullable String legalName;

    @Column(name = COLUMN_TIN, length = MAX_TIN_LENGTH)
    private @Nullable String tin;

    @Column(name = COLUMN_VAT_REGISTERED, nullable = false)
    private boolean vatRegistered;

    @Column(name = COLUMN_INVOICE_PREFIX, nullable = false, length = MAX_INVOICE_PREFIX_LENGTH)
    private String invoicePrefix;

    @Column(name = COLUMN_ADDRESS_LINE1, length = MAX_ADDRESS_LINE_LENGTH)
    private @Nullable String addressLine1;

    @Column(name = COLUMN_ADDRESS_LINE2, length = MAX_ADDRESS_LINE_LENGTH)
    private @Nullable String addressLine2;

    @Column(name = COLUMN_CITY, length = MAX_CITY_LENGTH)
    private @Nullable String city;

    @Column(name = COLUMN_REGION, length = MAX_REGION_LENGTH)
    private @Nullable String region;

    @Column(name = COLUMN_POSTAL_CODE, length = MAX_POSTAL_CODE_LENGTH)
    private @Nullable String postalCode;

    @Column(name = COLUMN_COUNTRY_CODE, length = COUNTRY_CODE_LENGTH)
    private @Nullable String countryCode;

    @Column(name = COLUMN_LOGO_FILE_ID)
    private @Nullable UUID logoFileId;

    @Column(name = COLUMN_CREATED_BY, nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = COLUMN_UPDATED_BY)
    private @Nullable UUID updatedBy;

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
        this.invoicePrefix = DEFAULT_INVOICE_PREFIX;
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
     * Returns the registered legal name, until the owner first saves the settings {@code null}.
     *
     * @return the {@code legalName}
     */
    public @Nullable String getLegalName() {
        return legalName;
    }

    /**
     * Returns the tax identification number, if the owner gave one.
     *
     * @return the {@code tin}
     */
    public @Nullable String getTin() {
        return tin;
    }

    /**
     * Returns whether the business charges VAT; {@code false} until the owner says otherwise.
     *
     * @return the {@code vatRegistered}
     */
    public boolean isVatRegistered() {
        return vatRegistered;
    }

    /**
     * Returns the prefix of invoices issued from now on, {@code DEFAULT_INVOICE_PREFIX} until the owner sets another.
     *
     * @return the {@code invoicePrefix}
     */
    public String getInvoicePrefix() {
        return invoicePrefix;
    }

    /**
     * Returns the first street address line, until the owner first saves the settings {@code null}.
     *
     * @return the {@code addressLine1}
     */
    public @Nullable String getAddressLine1() {
        return addressLine1;
    }

    /**
     * Returns the second street address line, if any.
     *
     * @return the {@code addressLine2}
     */
    public @Nullable String getAddressLine2() {
        return addressLine2;
    }

    /**
     * Returns the city or town, until the owner first saves the settings {@code null}.
     *
     * @return the {@code city}
     */
    public @Nullable String getCity() {
        return city;
    }

    /**
     * Returns the state, province or county, if the country uses one.
     *
     * @return the {@code region}
     */
    public @Nullable String getRegion() {
        return region;
    }

    /**
     * Returns the postal code, if the country uses one.
     *
     * @return the {@code postalCode}
     */
    public @Nullable String getPostalCode() {
        return postalCode;
    }

    /**
     * Returns the ISO 3166-1 alpha-2 country code, until the owner first saves the settings {@code null}.
     *
     * @return the {@code countryCode}
     */
    public @Nullable String getCountryCode() {
        return countryCode;
    }

    /**
     * Returns the StorageModule file ID of the logo, {@code null} until the owner uploads one.
     *
     * @return the {@code logoFileId}
     */
    public @Nullable UUID getLogoFileId() {
        return logoFileId;
    }

    /**
     * Returns the user who last saved the settings, {@code null} until then.
     *
     * @return the {@code updatedBy}
     */
    public @Nullable UUID getUpdatedBy() {
        return updatedBy;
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
