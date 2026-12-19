package com.crateo.customer.core.dto.request;

import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_ADDRESS;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_EMAIL;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NOTES;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_PHONE;
import static com.crateo.customer.core.CustomerTestFixtures.TIN;
import static com.crateo.customer.core.CustomerTestFixtures.supplierDetails;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_TIN_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_ADDRESS_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_NOTES_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_SUPPLIER_NAME_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests the Jakarta constraints on {@code SupplierReq}, which turn a malformed {@code POST /suppliers} body into a
 * {@code 400}, and {@code toDetails}.
 */
class SupplierReqTest {

    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATOR_FACTORY.getValidator();
    private static final String FILLER = "a";
    private static final String BAD_PHONE = "call me";
    private static final String BAD_EMAIL = "not-an-email";

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void closeFactory() {
        VALIDATOR_FACTORY.close();
    }

    /**
     * Verifies a full body, and one with only a name, pass.
     */
    @Test
    void acceptsValidBodies() {
        SupplierReq full = new SupplierReq(SUPPLIER_NAME, SUPPLIER_PHONE, SUPPLIER_EMAIL, SUPPLIER_ADDRESS, TIN,
                SUPPLIER_NOTES);
        SupplierReq nameOnly = new SupplierReq(SUPPLIER_NAME, null, null, null, null, null);

        assertThat(VALIDATOR.validate(full)).isEmpty();
        assertThat(VALIDATOR.validate(nameOnly)).isEmpty();
    }

    /**
     * Verifies a {@code null}, empty or blank name is refused.
     *
     * @param name the name
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void refusesABlankName(String name) {
        assertThat(VALIDATOR.validate(new SupplierReq(name, null, null, null, null, null))).hasSize(1);
    }

    /**
     * Verifies a value longer than its column, or a phone number or email that is not shaped like one, is refused.
     */
    @Test
    void refusesTooLongOrMalformedValues() {
        assertInvalid(new SupplierReq(FILLER.repeat(MAX_SUPPLIER_NAME_LENGTH + 1), null, null, null, null, null));
        assertInvalid(new SupplierReq(SUPPLIER_NAME, BAD_PHONE, null, null, null, null));
        assertInvalid(new SupplierReq(SUPPLIER_NAME, null, BAD_EMAIL, null, null, null));
        assertInvalid(new SupplierReq(SUPPLIER_NAME, null, null, FILLER.repeat(MAX_ADDRESS_LENGTH + 1), null, null));
        assertInvalid(new SupplierReq(SUPPLIER_NAME, null, null, null, FILLER.repeat(MAX_TIN_LENGTH + 1), null));
        assertInvalid(new SupplierReq(SUPPLIER_NAME, null, null, null, null, FILLER.repeat(MAX_NOTES_LENGTH + 1)));
    }

    /**
     * Verifies {@code toDetails} carries every value into the details.
     */
    @Test
    void toDetailsCarriesEveryValue() {
        SupplierReq body = new SupplierReq(SUPPLIER_NAME, SUPPLIER_PHONE, SUPPLIER_EMAIL, SUPPLIER_ADDRESS, TIN,
                SUPPLIER_NOTES);

        assertThat(body.toDetails()).isEqualTo(supplierDetails());
    }

    /**
     * Asserts {@code body} breaks exactly one constraint.
     *
     * @param body the body
     */
    private static void assertInvalid(SupplierReq body) {
        assertThat(VALIDATOR.validate(body)).hasSize(1);
    }
}
