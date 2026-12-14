package com.crateo.customer.core.model;

import static com.crateo.customer.core.CustomerTestFixtures.ADDRESS;
import static com.crateo.customer.core.CustomerTestFixtures.BUSINESS_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.CITY;
import static com.crateo.customer.core.CustomerTestFixtures.COUNTRY_CODE;
import static com.crateo.customer.core.CustomerTestFixtures.INVOICE_PREFIX;
import static com.crateo.customer.core.CustomerTestFixtures.LEGAL_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.LINE1;
import static com.crateo.customer.core.CustomerTestFixtures.LINE2;
import static com.crateo.customer.core.CustomerTestFixtures.NOW;
import static com.crateo.customer.core.CustomerTestFixtures.POSTAL_CODE;
import static com.crateo.customer.core.CustomerTestFixtures.REGION;
import static com.crateo.customer.core.CustomerTestFixtures.SETTINGS;
import static com.crateo.customer.core.CustomerTestFixtures.TIN;
import static com.crateo.customer.core.CustomerTestFixtures.VERSION;
import static com.crateo.customer.core.constant.BusinessConstants.DEFAULT_CURRENCY;
import static com.crateo.customer.core.constant.BusinessConstants.DEFAULT_INVOICE_PREFIX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.customer.core.entity.Business;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StoredBusinessSettings}: reading a business's settings, before and after its first save, and
 * building them from settings or a logo just saved.
 */
class StoredBusinessSettingsTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final long NEW_VERSION = 0L;
    private static final UUID LOGO_FILE_ID = Ids.newId();

    /**
     * Verifies a business never saved reads with its sign-up defaults and no legal name, TIN or address.
     */
    @Test
    void fromNewBusinessHasDefaults() {
        Business business = new Business(BUSINESS_ID, NOW, Ids.newId(), DEFAULT_CURRENCY, BUSINESS_NAME);

        StoredBusinessSettings stored = StoredBusinessSettings.from(business);

        assertThat(stored).isEqualTo(new StoredBusinessSettings(BUSINESS_ID, NEW_VERSION, BUSINESS_NAME, null, null,
                false, DEFAULT_INVOICE_PREFIX, null, null));
    }

    /**
     * Verifies a saved business reads with every setting, its address and its logo.
     */
    @Test
    void fromSavedBusinessHasEverySetting() {
        Business business = mock(Business.class);
        when(business.getId()).thenReturn(BUSINESS_ID);
        when(business.getVersion()).thenReturn(VERSION);
        when(business.getName()).thenReturn(BUSINESS_NAME);
        when(business.getLegalName()).thenReturn(LEGAL_NAME);
        when(business.getTin()).thenReturn(TIN);
        when(business.isVatRegistered()).thenReturn(true);
        when(business.getInvoicePrefix()).thenReturn(INVOICE_PREFIX);
        when(business.getAddressLine1()).thenReturn(LINE1);
        when(business.getAddressLine2()).thenReturn(LINE2);
        when(business.getCity()).thenReturn(CITY);
        when(business.getRegion()).thenReturn(REGION);
        when(business.getPostalCode()).thenReturn(POSTAL_CODE);
        when(business.getCountryCode()).thenReturn(COUNTRY_CODE);
        when(business.getLogoFileId()).thenReturn(LOGO_FILE_ID);

        StoredBusinessSettings stored = StoredBusinessSettings.from(business);

        assertThat(stored).isEqualTo(StoredBusinessSettings.of(BUSINESS_ID, SETTINGS, VERSION, LOGO_FILE_ID));
    }

    /**
     * Verifies settings just saved are copied with the business, the new version and the logo.
     */
    @Test
    void ofCopiesTheSavedSettings() {
        StoredBusinessSettings stored = StoredBusinessSettings.of(BUSINESS_ID, SETTINGS, VERSION, LOGO_FILE_ID);

        assertThat(stored).isEqualTo(new StoredBusinessSettings(BUSINESS_ID, VERSION, BUSINESS_NAME, LEGAL_NAME, TIN,
                true, INVOICE_PREFIX, ADDRESS, LOGO_FILE_ID));
    }

    /**
     * Verifies {@code withLogo} keeps every setting and replaces only the logo and the version.
     */
    @Test
    void withLogoReplacesLogoAndVersion() {
        StoredBusinessSettings stored = StoredBusinessSettings.of(BUSINESS_ID, SETTINGS, VERSION, LOGO_FILE_ID);

        StoredBusinessSettings changed = stored.withLogo(null, VERSION + 1);

        assertThat(changed).isEqualTo(StoredBusinessSettings.of(BUSINESS_ID, SETTINGS, VERSION + 1, null));
    }
}
