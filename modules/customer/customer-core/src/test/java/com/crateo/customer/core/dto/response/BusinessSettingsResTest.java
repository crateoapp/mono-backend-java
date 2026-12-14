package com.crateo.customer.core.dto.response;

import static com.crateo.customer.core.CustomerTestFixtures.BUSINESS_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.CITY;
import static com.crateo.customer.core.CustomerTestFixtures.COUNTRY_CODE;
import static com.crateo.customer.core.CustomerTestFixtures.INVOICE_PREFIX;
import static com.crateo.customer.core.CustomerTestFixtures.LEGAL_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.LINE1;
import static com.crateo.customer.core.CustomerTestFixtures.LINE2;
import static com.crateo.customer.core.CustomerTestFixtures.LOGO_URL;
import static com.crateo.customer.core.CustomerTestFixtures.POSTAL_CODE;
import static com.crateo.customer.core.CustomerTestFixtures.REGION;
import static com.crateo.customer.core.CustomerTestFixtures.SETTINGS;
import static com.crateo.customer.core.CustomerTestFixtures.TIN;
import static com.crateo.customer.core.CustomerTestFixtures.VERSION;
import static com.crateo.customer.core.constant.BusinessConstants.DEFAULT_INVOICE_PREFIX;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.customer.core.model.StoredBusinessSettings;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code BusinessSettingsRes} and {@code AddressRes}: the body built from stored settings, with and
 * without an address and a logo.
 */
class BusinessSettingsResTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final long NEW_VERSION = 0L;

    /**
     * Verifies saved settings map to a body with every setting, the address and the logo's link.
     */
    @Test
    void fromSavedSettings() {
        StoredBusinessSettings stored = StoredBusinessSettings.of(BUSINESS_ID, SETTINGS, VERSION, Ids.newId());

        BusinessSettingsRes response = BusinessSettingsRes.from(stored, LOGO_URL);

        assertThat(response).isEqualTo(new BusinessSettingsRes(BUSINESS_ID, VERSION, BUSINESS_NAME, LEGAL_NAME, TIN,
                true, INVOICE_PREFIX, new AddressRes(LINE1, LINE2, CITY, REGION, POSTAL_CODE, COUNTRY_CODE),
                LOGO_URL));
    }

    /**
     * Verifies settings never saved map to a body with no legal name, TIN, address or logo.
     */
    @Test
    void fromDefaultsHasNoAddress() {
        StoredBusinessSettings stored = new StoredBusinessSettings(BUSINESS_ID, NEW_VERSION, BUSINESS_NAME, null, null,
                false, DEFAULT_INVOICE_PREFIX, null, null);

        BusinessSettingsRes response = BusinessSettingsRes.from(stored, null);

        assertThat(response).isEqualTo(new BusinessSettingsRes(BUSINESS_ID, NEW_VERSION, BUSINESS_NAME, null, null,
                false, DEFAULT_INVOICE_PREFIX, null, null));
    }
}
