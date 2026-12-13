package com.crateo.customer.core.dto.response;

import com.crateo.customer.core.model.BusinessAddress;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * The business address in {@code GET /business} and {@code PUT /business}.
 *
 * @param line1       the street address
 * @param line2       more of the street address, or {@code null}
 * @param city        the city or town
 * @param region      the state, province or county, or {@code null}
 * @param postalCode  the postal code, or {@code null}
 * @param countryCode the ISO 3166-1 alpha-2 country code
 */
public record AddressRes(
        @NonNull String line1,
        @Nullable String line2,
        @NonNull String city,
        @Nullable String region,
        @Nullable String postalCode,
        @NonNull String countryCode
) {

    /**
     * Returns the response for {@code address}.
     *
     * @param address the stored address
     * @return the response
     */
    public static @NonNull AddressRes from(@NonNull BusinessAddress address) {
        return new AddressRes(address.line1(), address.line2(), address.city(), address.region(),
                address.postalCode(), address.countryCode());
    }
}
