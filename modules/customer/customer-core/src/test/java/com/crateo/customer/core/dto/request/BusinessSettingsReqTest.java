package com.crateo.customer.core.dto.request;

import static com.crateo.customer.api.CustomerApiConstants.FIELD_COUNTRY_CODE;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_INVOICE_PREFIX;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_TIN;
import static com.crateo.customer.core.CustomerTestFixtures.BUSINESS_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.CITY;
import static com.crateo.customer.core.CustomerTestFixtures.COUNTRY_CODE;
import static com.crateo.customer.core.CustomerTestFixtures.INVOICE_PREFIX;
import static com.crateo.customer.core.CustomerTestFixtures.LEGAL_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.LINE1;
import static com.crateo.customer.core.CustomerTestFixtures.TIN;
import static com.crateo.customer.core.CustomerTestFixtures.addressReq;
import static com.crateo.customer.core.CustomerTestFixtures.settingsReq;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests the Jakarta constraints on {@code BusinessSettingsReq} and its {@code AddressReq}, which turn a malformed
 * {@code PUT /business} body into a {@code 400} before any settings are built.
 */
class BusinessSettingsReqTest {

    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATOR_FACTORY.getValidator();
    private static final long NEGATIVE_VERSION = -1L;
    private static final String ONE_WORD_NAME = "Okafor";
    private static final String BLANK = "  ";

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void closeFactory() {
        VALIDATOR_FACTORY.close();
    }

    /**
     * Verifies a full body, and one with every optional part left out, pass.
     */
    @Test
    void acceptsValidBodies() {
        BusinessSettingsReq minimal = new BusinessSettingsReq(0L, BUSINESS_NAME, LEGAL_NAME, null, false,
                INVOICE_PREFIX, new AddressReq(LINE1, null, CITY, null, null, COUNTRY_CODE));

        assertThat(VALIDATOR.validate(settingsReq())).isEmpty();
        assertThat(VALIDATOR.validate(minimal)).isEmpty();
    }

    /**
     * Verifies a missing or negative version, a one-word name, a blank legal name, a missing VAT flag or a missing
     * address is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesMissingOrMalformedFields() {
        assertInvalid(
                new BusinessSettingsReq(null, BUSINESS_NAME, LEGAL_NAME, TIN, true, INVOICE_PREFIX, addressReq()));
        assertInvalid(new BusinessSettingsReq(NEGATIVE_VERSION, BUSINESS_NAME, LEGAL_NAME, TIN, true, INVOICE_PREFIX,
                addressReq()));
        assertInvalid(new BusinessSettingsReq(0L, ONE_WORD_NAME, LEGAL_NAME, TIN, true, INVOICE_PREFIX, addressReq()));
        assertInvalid(new BusinessSettingsReq(0L, BUSINESS_NAME, BLANK, TIN, true, INVOICE_PREFIX, addressReq()));
        assertInvalid(new BusinessSettingsReq(0L, BUSINESS_NAME, LEGAL_NAME, TIN, null, INVOICE_PREFIX, addressReq()));
        assertInvalid(new BusinessSettingsReq(0L, BUSINESS_NAME, LEGAL_NAME, TIN, true, INVOICE_PREFIX, null));
    }

    /**
     * Verifies the nested address is validated: a blank first line or city is refused.
     */
    @Test
    void refusesInvalidAddress() {
        assertInvalid(new BusinessSettingsReq(0L, BUSINESS_NAME, LEGAL_NAME, TIN, true, INVOICE_PREFIX,
                new AddressReq(BLANK, null, CITY, null, null, COUNTRY_CODE)));
        assertInvalid(new BusinessSettingsReq(0L, BUSINESS_NAME, LEGAL_NAME, TIN, true, INVOICE_PREFIX,
                new AddressReq(LINE1, null, BLANK, null, null, COUNTRY_CODE)));
    }

    /**
     * Verifies TINs in other countries' formats pass.
     *
     * @param tin a valid TIN
     */
    @ParameterizedTest
    @ValueSource(strings = {"12345678-0001", "A1234", "GB 123 4567 89", "DE123456789", "12.345.678/0001-95"})
    void tinAcceptsInternationalFormats(String tin) {
        assertThat(VALIDATOR.validateValue(BusinessSettingsReq.class, FIELD_TIN, tin)).isEmpty();
    }

    /**
     * Verifies TINs that are too short or too long, or start or end with a separator or hold other characters, are
     * refused.
     *
     * @param tin an invalid TIN
     */
    @ParameterizedTest
    @ValueSource(strings = {"1234", "123456789012345678901", "-12345", "12345-", "1234_5678", " 12345"})
    void tinRefusesMalformed(String tin) {
        assertThat(VALIDATOR.validateValue(BusinessSettingsReq.class, FIELD_TIN, tin)).isNotEmpty();
    }

    /**
     * Verifies invoice prefixes of 1–10 capitals, digits and inner hyphens pass.
     *
     * @param prefix a valid prefix
     */
    @ParameterizedTest
    @ValueSource(strings = {"INV", "A", "OKD-24", "2026", "ABCDEFGHIJ"})
    void invoicePrefixAcceptsCapitalsDigitsAndHyphens(String prefix) {
        assertThat(VALIDATOR.validateValue(BusinessSettingsReq.class, FIELD_INVOICE_PREFIX, prefix)).isEmpty();
    }

    /**
     * Verifies lower-case, over-long, hyphen-first, spaced or blank prefixes are refused.
     *
     * @param prefix an invalid prefix
     */
    @ParameterizedTest
    @ValueSource(strings = {"inv", "ABCDEFGHIJK", "-INV", "IN V", "INV/", BLANK})
    void invoicePrefixRefusesOthers(String prefix) {
        assertThat(VALIDATOR.validateValue(BusinessSettingsReq.class, FIELD_INVOICE_PREFIX, prefix)).isNotEmpty();
    }

    /**
     * Verifies a country code that is not two capitals is refused; whether it names a real country is checked later.
     *
     * @param countryCode an invalid code
     */
    @ParameterizedTest
    @ValueSource(strings = {"ng", "NGA", "N", "N1", BLANK})
    void countryCodeRefusesOtherShapes(String countryCode) {
        assertThat(VALIDATOR.validateValue(AddressReq.class, FIELD_COUNTRY_CODE, countryCode)).isNotEmpty();
    }

    /**
     * Asserts {@code request} has at least one violation.
     *
     * @param request the body
     */
    private static void assertInvalid(BusinessSettingsReq request) {
        Set<ConstraintViolation<BusinessSettingsReq>> violations = VALIDATOR.validate(request);
        assertThat(violations).isNotEmpty();
    }
}
