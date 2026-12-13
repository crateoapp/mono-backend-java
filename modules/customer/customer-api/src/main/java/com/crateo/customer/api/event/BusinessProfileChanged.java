package com.crateo.customer.api.event;

import static com.crateo.customer.api.CustomerApiConstants.AGGREGATE_BUSINESS;
import static com.crateo.customer.api.CustomerApiConstants.BUSINESS_PROFILE_CHANGED_VERSION;
import static com.crateo.customer.api.CustomerApiConstants.EVENT_BUSINESS_PROFILE_CHANGED;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_ADDRESS;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_CITY;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_COUNTRY_CODE;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_INVOICE_PREFIX;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_LEGAL_NAME;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_LINE1;
import static com.crateo.customer.api.CustomerApiConstants.TOPIC_BUSINESS_PROFILE_CHANGED;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.event.DomainEvent;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A business's settings were saved: its names, tax details, invoice prefix and address as they now stand. Consumers
 * (e.g. an invoice header cache) replace what they hold; the envelope's aggregate version orders the events.
 *
 * @param businessId    the business, also the aggregate ID and Kafka key
 * @param name          the trading name
 * @param legalName     the registered legal name
 * @param tin           the tax identification number, if any
 * @param vatRegistered whether the business charges VAT
 * @param invoicePrefix the prefix of invoices issued from now on
 * @param address       the business address
 */
public record BusinessProfileChanged(
        @NotNull UUID businessId,
        @NotBlank String name,
        @NotBlank String legalName,
        @Nullable String tin,
        boolean vatRegistered,
        @NotBlank String invoicePrefix,
        @NotNull @Valid Address address
) implements DomainEvent {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code businessId} or {@code address} is
     *                         null, or {@code name}, {@code legalName} or {@code invoicePrefix} is blank
     */
    public BusinessProfileChanged {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireNotBlank(legalName, FIELD_LEGAL_NAME);
        Guards.requireNotBlank(invoicePrefix, FIELD_INVOICE_PREFIX);
        Guards.requireNonNull(address, FIELD_ADDRESS);
    }

    @Override
    public @NonNull String eventType() {
        return EVENT_BUSINESS_PROFILE_CHANGED;
    }

    @Override
    public int eventVersion() {
        return BUSINESS_PROFILE_CHANGED_VERSION;
    }

    @Override
    public @NonNull String aggregateType() {
        return AGGREGATE_BUSINESS;
    }

    @Override
    public @NonNull String aggregateId() {
        return businessId.toString();
    }

    @Override
    public @NonNull String topic() {
        return TOPIC_BUSINESS_PROFILE_CHANGED;
    }

    /**
     * The business address, in a shape that fits any country.
     *
     * @param line1       the street address
     * @param line2       more of the street address, if any
     * @param city        the city or town
     * @param region      the state, province or county, if the country uses one
     * @param postalCode  the postal code, if the country uses one
     * @param countryCode the ISO 3166-1 alpha-2 country code, e.g. {@code NG}
     */
    public record Address(
            @NotBlank String line1,
            @Nullable String line2,
            @NotBlank String city,
            @Nullable String region,
            @Nullable String postalCode,
            @NotBlank String countryCode
    ) {

        /**
         * Validates the record.
         *
         * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code line1}, {@code city} or
         *                         {@code countryCode} is blank
         */
        public Address {
            Guards.requireNotBlank(line1, FIELD_LINE1);
            Guards.requireNotBlank(city, FIELD_CITY);
            Guards.requireNotBlank(countryCode, FIELD_COUNTRY_CODE);
        }
    }
}
