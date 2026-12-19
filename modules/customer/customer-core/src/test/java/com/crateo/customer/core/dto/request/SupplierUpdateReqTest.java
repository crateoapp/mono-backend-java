package com.crateo.customer.core.dto.request;

import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_ADDRESS;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_EMAIL;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NOTES;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_PHONE;
import static com.crateo.customer.core.CustomerTestFixtures.TIN;
import static com.crateo.customer.core.CustomerTestFixtures.VERSION;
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
 * Tests the Jakarta constraints on {@code SupplierUpdateReq}, which turn a malformed {@code PUT /suppliers/{id}} body
 * into a {@code 400}, and {@code toDetails}.
 */
class SupplierUpdateReqTest {

    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATOR_FACTORY.getValidator();
    private static final String FILLER = "a";
    private static final String BAD_PHONE = "call me";
    private static final String BAD_EMAIL = "not-an-email";
    private static final long NEGATIVE_VERSION = -1L;

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void closeFactory() {
        VALIDATOR_FACTORY.close();
    }

    /**
     * Verifies a full body, one with only a version and name, and one at version zero pass.
     */
    @Test
    void acceptsValidBodies() {
        SupplierUpdateReq full = new SupplierUpdateReq(VERSION, SUPPLIER_NAME, SUPPLIER_PHONE, SUPPLIER_EMAIL,
                SUPPLIER_ADDRESS, TIN, SUPPLIER_NOTES);
        SupplierUpdateReq nameOnly = new SupplierUpdateReq(0L, SUPPLIER_NAME, null, null, null, null, null);

        assertThat(VALIDATOR.validate(full)).isEmpty();
        assertThat(VALIDATOR.validate(nameOnly)).isEmpty();
    }

    /**
     * Verifies a missing or negative version is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesAMissingOrNegativeVersion() {
        assertInvalid(new SupplierUpdateReq(null, SUPPLIER_NAME, null, null, null, null, null));
        assertInvalid(new SupplierUpdateReq(NEGATIVE_VERSION, SUPPLIER_NAME, null, null, null, null, null));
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
        assertInvalid(new SupplierUpdateReq(VERSION, name, null, null, null, null, null));
    }

    /**
     * Verifies a value longer than its column, or a phone number or email that is not shaped like one, is refused.
     */
    @Test
    void refusesTooLongOrMalformedValues() {
        assertInvalid(new SupplierUpdateReq(VERSION, FILLER.repeat(MAX_SUPPLIER_NAME_LENGTH + 1), null, null, null,
                null, null));
        assertInvalid(new SupplierUpdateReq(VERSION, SUPPLIER_NAME, BAD_PHONE, null, null, null, null));
        assertInvalid(new SupplierUpdateReq(VERSION, SUPPLIER_NAME, null, BAD_EMAIL, null, null, null));
        assertInvalid(new SupplierUpdateReq(VERSION, SUPPLIER_NAME, null, null, FILLER.repeat(MAX_ADDRESS_LENGTH + 1),
                null, null));
        assertInvalid(new SupplierUpdateReq(VERSION, SUPPLIER_NAME, null, null, null,
                FILLER.repeat(MAX_TIN_LENGTH + 1), null));
        assertInvalid(new SupplierUpdateReq(VERSION, SUPPLIER_NAME, null, null, null, null,
                FILLER.repeat(MAX_NOTES_LENGTH + 1)));
    }

    /**
     * Verifies {@code toDetails} carries every value into the details, and leaves the version out.
     */
    @Test
    void toDetailsCarriesEveryValue() {
        SupplierUpdateReq body = new SupplierUpdateReq(VERSION, SUPPLIER_NAME, SUPPLIER_PHONE, SUPPLIER_EMAIL,
                SUPPLIER_ADDRESS, TIN, SUPPLIER_NOTES);

        assertThat(body.toDetails()).isEqualTo(supplierDetails());
    }

    /**
     * Asserts {@code body} breaks exactly one constraint.
     *
     * @param body the body
     */
    private static void assertInvalid(SupplierUpdateReq body) {
        assertThat(VALIDATOR.validate(body)).hasSize(1);
    }
}
