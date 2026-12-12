package com.crateo.verification.api.dto.result;

import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_INVITE_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code UseInviteResult}.
 */
class UseInviteResultTest {

    /**
     * Verifies the result keeps its invite ID.
     */
    @Test
    void keepsInviteId() {
        UUID inviteId = Ids.newId();

        assertThat(new UseInviteResult(inviteId).inviteId()).isEqualTo(inviteId);
    }

    /**
     * Verifies a {@code null} invite ID is rejected with {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullInviteId() {
        Throwable thrown = catchThrowable(() -> new UseInviteResult(null));

        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(MSG_REQUIRED, FIELD_INVITE_ID));
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
