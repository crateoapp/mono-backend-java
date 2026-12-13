package com.crateo.customer.core.model;

import static com.crateo.customer.api.CustomerApiConstants.FIELD_ADDRESS;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_INVOICE_PREFIX;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_LEGAL_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.ADDRESS;
import static com.crateo.customer.core.CustomerTestFixtures.BUSINESS_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.INVOICE_PREFIX;
import static com.crateo.customer.core.CustomerTestFixtures.LEGAL_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.SETTINGS;
import static com.crateo.customer.core.CustomerTestFixtures.TIN;
import static com.crateo.customer.core.CustomerTestFixtures.VERSION;
import static com.crateo.customer.core.CustomerTestFixtures.addressReq;
import static com.crateo.customer.core.CustomerTestFixtures.assertValidationFailure;
import static com.crateo.customer.core.CustomerTestFixtures.settingsReq;
import static com.crateo.customer.core.constant.BusinessConstants.MSG_TIN_REQUIRED_WHEN_VAT_REGISTERED;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.customer.api.event.BusinessProfileChanged;
import com.crateo.customer.core.dto.request.BusinessSettingsReq;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code BusinessSettings}: building it from a request, the VAT-without-TIN rule, its other checks, and
 * the event it builds.
 */
class BusinessSettingsTest {

    private static final String PADDING = "  ";

    /**
     * Verifies a request's settings and address are copied as they are.
     */
    @Test
    void fromCopiesTheRequest() {
        assertThat(BusinessSettings.from(settingsReq())).isEqualTo(SETTINGS);
    }

    /**
     * Verifies the names and TIN are trimmed.
     */
    @Test
    void fromTrims() {
        BusinessSettingsReq request = new BusinessSettingsReq(VERSION, PADDING + BUSINESS_NAME + PADDING,
                PADDING + LEGAL_NAME + PADDING, PADDING + TIN + PADDING, true, INVOICE_PREFIX, addressReq());

        assertThat(BusinessSettings.from(request)).isEqualTo(SETTINGS);
    }

    /**
     * Verifies a blank TIN is stored as {@code null} for a business that is not VAT-registered.
     *
     * @param tin the blank TIN
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {PADDING})
    void fromDropsBlankTin(String tin) {
        BusinessSettingsReq request = new BusinessSettingsReq(VERSION, BUSINESS_NAME, LEGAL_NAME, tin, false,
                INVOICE_PREFIX, addressReq());

        assertThat(BusinessSettings.from(request).tin()).isNull();
    }

    /**
     * Verifies a VAT-registered business without a TIN is rejected with {@code MSG_TIN_REQUIRED_WHEN_VAT_REGISTERED},
     * also when the request's TIN is only blanks.
     */
    @Test
    void rejectsVatRegisteredWithoutTin() {
        assertValidationFailure(
                () -> new BusinessSettings(BUSINESS_NAME, LEGAL_NAME, null, true, INVOICE_PREFIX, ADDRESS),
                MSG_TIN_REQUIRED_WHEN_VAT_REGISTERED);
        BusinessSettingsReq request = new BusinessSettingsReq(VERSION, BUSINESS_NAME, LEGAL_NAME, PADDING, true,
                INVOICE_PREFIX, addressReq());
        assertValidationFailure(() -> BusinessSettings.from(request), MSG_TIN_REQUIRED_WHEN_VAT_REGISTERED);
    }

    /**
     * Verifies a blank name, legal name or invoice prefix is rejected with {@code MSG_BLANK} naming it.
     *
     * @param blank the blank value
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {PADDING})
    void rejectsBlankText(String blank) {
        assertValidationFailure(() -> new BusinessSettings(blank, LEGAL_NAME, TIN, true, INVOICE_PREFIX, ADDRESS),
                String.format(MSG_BLANK, FIELD_NAME));
        assertValidationFailure(() -> new BusinessSettings(BUSINESS_NAME, blank, TIN, true, INVOICE_PREFIX, ADDRESS),
                String.format(MSG_BLANK, FIELD_LEGAL_NAME));
        assertValidationFailure(() -> new BusinessSettings(BUSINESS_NAME, LEGAL_NAME, TIN, true, blank, ADDRESS),
                String.format(MSG_BLANK, FIELD_INVOICE_PREFIX));
    }

    /**
     * Verifies a {@code null} address is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullAddress() {
        assertValidationFailure(
                () -> new BusinessSettings(BUSINESS_NAME, LEGAL_NAME, TIN, true, INVOICE_PREFIX, null),
                String.format(MSG_REQUIRED, FIELD_ADDRESS));
    }

    /**
     * Verifies the event carries the business and every setting.
     */
    @Test
    void changedEventCarriesEverySetting() {
        UUID businessId = Ids.newId();

        BusinessProfileChanged event = SETTINGS.changedEvent(businessId);

        assertThat(event).isEqualTo(new BusinessProfileChanged(businessId, BUSINESS_NAME, LEGAL_NAME, TIN, true,
                INVOICE_PREFIX, ADDRESS.toEvent()));
    }

    /**
     * Verifies the event refuses a {@code null} business with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void changedEventRejectsNullBusiness() {
        assertValidationFailure(() -> SETTINGS.changedEvent(null), String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
    }
}
