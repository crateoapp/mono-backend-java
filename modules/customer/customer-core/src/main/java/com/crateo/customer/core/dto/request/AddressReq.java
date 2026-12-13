package com.crateo.customer.core.dto.request;

import static com.crateo.customer.core.constant.BusinessConstants.COUNTRY_CODE_REGEX;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_ADDRESS_LINE_LENGTH;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_CITY_LENGTH;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_POSTAL_CODE_LENGTH;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_REGION_LENGTH;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * The business address in {@code BusinessSettingsReq}, in a shape that fits any country.
 *
 * @param line1       the street address
 * @param line2       more of the street address, if any
 * @param city        the city or town
 * @param region      the state, province or county, if the country uses one
 * @param postalCode  the postal code, if the country uses one
 * @param countryCode the ISO 3166-1 alpha-2 country code in capitals, e.g. {@code NG}
 */
public record AddressReq(
        @NotBlank @Size(max = MAX_ADDRESS_LINE_LENGTH) String line1,
        @Nullable @Size(max = MAX_ADDRESS_LINE_LENGTH) String line2,
        @NotBlank @Size(max = MAX_CITY_LENGTH) String city,
        @Nullable @Size(max = MAX_REGION_LENGTH) String region,
        @Nullable @Size(max = MAX_POSTAL_CODE_LENGTH) String postalCode,
        @NotBlank @Pattern(regexp = COUNTRY_CODE_REGEX) String countryCode
) {
}
