package com.crateo.customer.core.dto.request;

import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NAME;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_SUPPLIER_NAME_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

/**
 * Tests {@code SupplierPageReq}: its filters default to none, are kept as set, and the name prefix is limited to the
 * longest name.
 */
class SupplierPageReqTest {

    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATOR_FACTORY.getValidator();
    private static final String FILLER = "a";

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void closeFactory() {
        VALIDATOR_FACTORY.close();
    }

    /**
     * Verifies a new request has no filters and is valid.
     */
    @Test
    void startsWithoutFilters() {
        SupplierPageReq query = new SupplierPageReq();

        assertThat(query.getActive()).isNull();
        assertThat(query.getNamePrefix()).isNull();
        assertThat(VALIDATOR.validate(query)).isEmpty();
    }

    /**
     * Verifies the filters read back as set.
     */
    @Test
    void keepsTheFilters() {
        SupplierPageReq query = new SupplierPageReq();

        query.setActive(false);
        query.setNamePrefix(SUPPLIER_NAME);

        assertThat(query.getActive()).isFalse();
        assertThat(query.getNamePrefix()).isEqualTo(SUPPLIER_NAME);
        assertThat(VALIDATOR.validate(query)).isEmpty();
    }

    /**
     * Verifies a name prefix longer than {@code MAX_SUPPLIER_NAME_LENGTH} is refused, and one of exactly that length
     * passes.
     */
    @Test
    void limitsTheNamePrefix() {
        SupplierPageReq longest = new SupplierPageReq();
        longest.setNamePrefix(FILLER.repeat(MAX_SUPPLIER_NAME_LENGTH));
        SupplierPageReq tooLong = new SupplierPageReq();
        tooLong.setNamePrefix(FILLER.repeat(MAX_SUPPLIER_NAME_LENGTH + 1));

        assertThat(VALIDATOR.validate(longest)).isEmpty();
        assertThat(VALIDATOR.validate(tooLong)).hasSize(1);
    }
}
