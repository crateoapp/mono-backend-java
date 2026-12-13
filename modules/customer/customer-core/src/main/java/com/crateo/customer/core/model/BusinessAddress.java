package com.crateo.customer.core.model;

import static com.crateo.customer.api.CustomerApiConstants.FIELD_CITY;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_COUNTRY_CODE;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_LINE1;
import static com.crateo.customer.core.constant.BusinessConstants.ISO_COUNTRY_CODES;
import static com.crateo.customer.core.constant.BusinessConstants.MSG_UNKNOWN_COUNTRY;

import com.crateo.customer.api.event.BusinessProfileChanged;
import com.crateo.customer.core.dto.request.AddressReq;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A business address as stored: trimmed, with optional parts {@code null} rather than blank, in a shape that fits any
 * country.
 *
 * @param line1       the street address
 * @param line2       more of the street address, if any
 * @param city        the city or town
 * @param region      the state, province or county, if the country uses one
 * @param postalCode  the postal code, if the country uses one
 * @param countryCode the ISO 3166-1 alpha-2 country code, e.g. {@code NG}
 */
public record BusinessAddress(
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
     *                         {@code countryCode} is blank, or {@code countryCode} is in no {@code ISO_COUNTRY_CODES}
     */
    public BusinessAddress {
        Guards.requireNotBlank(line1, FIELD_LINE1);
        Guards.requireNotBlank(city, FIELD_CITY);
        Guards.requireNotBlank(countryCode, FIELD_COUNTRY_CODE);
        if (!ISO_COUNTRY_CODES.contains(countryCode)) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED,
                    String.format(MSG_UNKNOWN_COUNTRY, countryCode));
        }
    }

    /**
     * Builds the stored address from {@code request}: required parts trimmed, blank optional parts {@code null}.
     *
     * @param request the address as sent
     * @return the address to store
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when the country code names no country
     */
    public static @NonNull BusinessAddress from(@NotNull AddressReq request) {
        return new BusinessAddress(request.line1().trim(), StringUtils.trimToNull(request.line2()),
                request.city().trim(), StringUtils.trimToNull(request.region()),
                StringUtils.trimToNull(request.postalCode()), request.countryCode());
    }

    /**
     * Copies the address into the {@code BusinessProfileChanged} event's shape.
     *
     * @return the event's address
     */
    public BusinessProfileChanged.@NonNull Address toEvent() {
        return new BusinessProfileChanged.Address(line1, line2, city, region, postalCode, countryCode);
    }
}
