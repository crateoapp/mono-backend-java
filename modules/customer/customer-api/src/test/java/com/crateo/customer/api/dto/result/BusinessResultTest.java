package com.crateo.customer.api.dto.result;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code BusinessResult}.
 */
class BusinessResultTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final String NAME = "Okafor Distribution";

    /**
     * Verifies the result keeps its business ID and name.
     */
    @Test
    void keepsComponents() {
        BusinessResult result = new BusinessResult(BUSINESS_ID, NAME);

        assertThat(result.businessId()).isEqualTo(BUSINESS_ID);
        assertThat(result.name()).isEqualTo(NAME);
    }

    /**
     * Verifies a {@code null} business ID is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullBusinessId() {
        assertValidationFailure(() -> new BusinessResult(null, NAME), String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
    }

    /**
     * Verifies a {@code null}, empty or whitespace-only name is rejected with {@code MSG_BLANK}.
     *
     * @param name the blank name
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankName(String name) {
        assertValidationFailure(() -> new BusinessResult(BUSINESS_ID, name), String.format(MSG_BLANK, FIELD_NAME));
    }

    /**
     * Asserts {@code call} fails with {@code COMMON_VALIDATION_FAILED} and {@code detail}.
     *
     * @param call   the call expected to fail
     * @param detail the expected message
     */
    private static void assertValidationFailure(ThrowingCallable call, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
