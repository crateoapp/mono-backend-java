package com.crateo.customer.core.dto.request;

import static com.crateo.customer.core.CustomerTestFixtures.VERSION;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

/**
 * Tests the Jakarta constraints on {@code BusinessLogoReq} and {@code BusinessVersionReq}, which turn a logo upload or
 * removal without a valid version, or an upload without a file, into a {@code 400}.
 */
class BusinessLogoReqTest {

    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATOR_FACTORY.getValidator();
    private static final long NEGATIVE_VERSION = -1L;
    private static final String FILE_PART = "file";
    private static final MockMultipartFile FILE = new MockMultipartFile(FILE_PART, new byte[] {1});

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void closeFactory() {
        VALIDATOR_FACTORY.close();
    }

    /**
     * Verifies an upload with a version and a file passes.
     */
    @Test
    void acceptsAValidUpload() {
        assertThat(VALIDATOR.validate(new BusinessLogoReq(VERSION, FILE))).isEmpty();
    }

    /**
     * Verifies an upload with a missing or negative version, or no file, is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesAnUploadWithoutVersionOrFile() {
        assertThat(VALIDATOR.validate(new BusinessLogoReq(null, FILE))).isNotEmpty();
        assertThat(VALIDATOR.validate(new BusinessLogoReq(NEGATIVE_VERSION, FILE))).isNotEmpty();
        assertThat(VALIDATOR.validate(new BusinessLogoReq(VERSION, null))).isNotEmpty();
    }

    /**
     * Verifies a removal passes with a version and is refused without one or with a negative one.
     */
    @Test
    void removalNeedsAVersion() {
        BusinessVersionReq query = new BusinessVersionReq();
        assertThat(VALIDATOR.validate(query)).isNotEmpty();

        query.setVersion(NEGATIVE_VERSION);
        assertThat(VALIDATOR.validate(query)).isNotEmpty();

        query.setVersion(VERSION);
        assertThat(VALIDATOR.validate(query)).isEmpty();
        assertThat(query.getVersion()).isEqualTo(VERSION);
    }
}
