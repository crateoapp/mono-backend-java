package com.crateo.customer.core.model;

import static com.crateo.customer.api.CustomerApiConstants.FIELD_CITY;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_COUNTRY_CODE;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_LINE1;
import static com.crateo.customer.core.CustomerTestFixtures.ADDRESS;
import static com.crateo.customer.core.CustomerTestFixtures.CITY;
import static com.crateo.customer.core.CustomerTestFixtures.COUNTRY_CODE;
import static com.crateo.customer.core.CustomerTestFixtures.LINE1;
import static com.crateo.customer.core.CustomerTestFixtures.LINE2;
import static com.crateo.customer.core.CustomerTestFixtures.POSTAL_CODE;
import static com.crateo.customer.core.CustomerTestFixtures.REGION;
import static com.crateo.customer.core.CustomerTestFixtures.addressReq;
import static com.crateo.customer.core.CustomerTestFixtures.assertValidationFailure;
import static com.crateo.customer.core.constant.BusinessConstants.MSG_UNKNOWN_COUNTRY;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.customer.api.event.BusinessProfileChanged;
import com.crateo.customer.core.dto.request.AddressReq;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code BusinessAddress}: building it from a request, its checks, and its event shape.
 */
class BusinessAddressTest {

    private static final String PADDING = "  ";
    private static final String UNKNOWN_COUNTRY = "XX";

    /**
     * Verifies a request's parts are copied as they are.
     */
    @Test
    void fromCopiesTheRequest() {
        assertThat(BusinessAddress.from(addressReq())).isEqualTo(ADDRESS);
    }

    /**
     * Verifies required parts are trimmed and optional parts are trimmed, a blank one stored as {@code null}.
     */
    @Test
    void fromTrimsAndDropsBlankOptionalParts() {
        AddressReq request = new AddressReq(PADDING + LINE1 + PADDING, PADDING, PADDING + CITY + PADDING,
                PADDING + REGION + PADDING, PADDING, COUNTRY_CODE);

        BusinessAddress address = BusinessAddress.from(request);

        assertThat(address).isEqualTo(new BusinessAddress(LINE1, null, CITY, REGION, null, COUNTRY_CODE));
    }

    /**
     * Verifies a well-formed code that names no country is rejected with {@code MSG_UNKNOWN_COUNTRY}.
     */
    @Test
    void rejectsUnknownCountry() {
        assertValidationFailure(() -> new BusinessAddress(LINE1, null, CITY, null, null, UNKNOWN_COUNTRY),
                String.format(MSG_UNKNOWN_COUNTRY, UNKNOWN_COUNTRY));
    }

    /**
     * Verifies a blank first line, city or country code is rejected with {@code MSG_BLANK} naming it.
     *
     * @param blank the blank value
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {PADDING})
    void rejectsBlankRequiredParts(String blank) {
        assertValidationFailure(() -> new BusinessAddress(blank, null, CITY, null, null, COUNTRY_CODE),
                String.format(MSG_BLANK, FIELD_LINE1));
        assertValidationFailure(() -> new BusinessAddress(LINE1, null, blank, null, null, COUNTRY_CODE),
                String.format(MSG_BLANK, FIELD_CITY));
        assertValidationFailure(() -> new BusinessAddress(LINE1, null, CITY, null, null, blank),
                String.format(MSG_BLANK, FIELD_COUNTRY_CODE));
    }

    /**
     * Verifies the event address carries every part.
     */
    @Test
    void toEventCopiesEveryPart() {
        assertThat(ADDRESS.toEvent()).isEqualTo(
                new BusinessProfileChanged.Address(LINE1, LINE2, CITY, REGION, POSTAL_CODE, COUNTRY_CODE));
    }
}
