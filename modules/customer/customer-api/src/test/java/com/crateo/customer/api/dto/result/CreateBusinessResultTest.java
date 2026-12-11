package com.crateo.customer.api.dto.result;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code CreateBusinessResult}.
 */
class CreateBusinessResultTest {

    /**
     * Verifies the result keeps its business ID.
     */
    @Test
    void keepsBusinessId() {
        UUID businessId = Ids.newId();

        assertThat(new CreateBusinessResult(businessId).businessId()).isEqualTo(businessId);
    }

    /**
     * Verifies a {@code null} business ID is rejected with {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullBusinessId() {
        Throwable thrown = catchThrowable(() -> new CreateBusinessResult(null));

        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
