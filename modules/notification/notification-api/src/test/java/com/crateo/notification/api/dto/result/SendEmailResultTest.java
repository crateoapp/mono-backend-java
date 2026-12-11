package com.crateo.notification.api.dto.result;

import static com.crateo.notification.api.NotificationApiConstants.FIELD_DELIVERY_ID;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code SendEmailResult}.
 */
class SendEmailResultTest {

    /**
     * Verifies the result keeps its delivery ID.
     */
    @Test
    void keepsDeliveryId() {
        UUID deliveryId = Ids.newId();

        assertThat(new SendEmailResult(deliveryId).deliveryId()).isEqualTo(deliveryId);
    }

    /**
     * Verifies a {@code null} delivery ID is rejected with {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullDeliveryId() {
        Throwable thrown = catchThrowable(() -> new SendEmailResult(null));

        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(MSG_REQUIRED, FIELD_DELIVERY_ID));
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
