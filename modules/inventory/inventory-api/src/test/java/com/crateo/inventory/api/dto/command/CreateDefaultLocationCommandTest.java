package com.crateo.inventory.api.dto.command;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code CreateDefaultLocationCommand}'s checks: every component is required.
 */
class CreateDefaultLocationCommandTest {

    private static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID CREATED_BY = Ids.newId();

    /**
     * Verifies a valid command keeps every component as given.
     */
    @Test
    void keepsComponents() {
        CreateDefaultLocationCommand command = new CreateDefaultLocationCommand(KEY, BUSINESS_ID, CREATED_BY);

        assertThat(command.idempotencyKey()).isEqualTo(KEY);
        assertThat(command.businessId()).isEqualTo(BUSINESS_ID);
        assertThat(command.createdBy()).isEqualTo(CREATED_BY);
    }

    /**
     * Verifies a {@code null} key, business or creator is rejected with {@code MSG_REQUIRED} naming that component.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullComponents() {
        assertValidationFailure(() -> new CreateDefaultLocationCommand(null, BUSINESS_ID, CREATED_BY),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
        assertValidationFailure(() -> new CreateDefaultLocationCommand(KEY, null, CREATED_BY),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new CreateDefaultLocationCommand(KEY, BUSINESS_ID, null),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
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
