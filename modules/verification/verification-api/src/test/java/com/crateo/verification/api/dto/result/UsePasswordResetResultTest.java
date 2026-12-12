package com.crateo.verification.api.dto.result;

import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code UsePasswordResetResult}.
 */
class UsePasswordResetResultTest {

    /**
     * Verifies the result keeps its user ID.
     */
    @Test
    void keepsUserId() {
        UUID userId = Ids.newId();

        assertThat(new UsePasswordResetResult(userId).userId()).isEqualTo(userId);
    }

    /**
     * Verifies a {@code null} user ID is rejected with {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullUserId() {
        Throwable thrown = catchThrowable(() -> new UsePasswordResetResult(null));

        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(String.format(MSG_REQUIRED, FIELD_USER_ID));
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
