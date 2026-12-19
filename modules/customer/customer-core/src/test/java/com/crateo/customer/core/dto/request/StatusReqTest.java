package com.crateo.customer.core.dto.request;

import static com.crateo.customer.core.CustomerTestFixtures.VERSION;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

/**
 * Tests the Jakarta constraints on {@code StatusReq}, which turn a malformed {@code PATCH .../status} body into a
 * {@code 400}.
 */
class StatusReqTest {

    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATOR_FACTORY.getValidator();
    private static final long NEGATIVE_VERSION = -1L;

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void closeFactory() {
        VALIDATOR_FACTORY.close();
    }

    /**
     * Verifies a body that deactivates, one that reactivates, and one at version zero pass.
     */
    @Test
    void acceptsValidBodies() {
        assertThat(VALIDATOR.validate(new StatusReq(VERSION, false))).isEmpty();
        assertThat(VALIDATOR.validate(new StatusReq(VERSION, true))).isEmpty();
        assertThat(VALIDATOR.validate(new StatusReq(0L, true))).isEmpty();
    }

    /**
     * Verifies a missing or negative version, or a missing state, is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesMissingOrNegativeValues() {
        assertThat(VALIDATOR.validate(new StatusReq(null, true))).hasSize(1);
        assertThat(VALIDATOR.validate(new StatusReq(NEGATIVE_VERSION, true))).hasSize(1);
        assertThat(VALIDATOR.validate(new StatusReq(VERSION, null))).hasSize(1);
    }
}
