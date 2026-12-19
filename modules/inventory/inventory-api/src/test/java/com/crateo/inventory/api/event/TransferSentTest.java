package com.crateo.inventory.api.event;

import static com.crateo.inventory.api.InventoryApiConstants.AGGREGATE_TRANSFER;
import static com.crateo.inventory.api.InventoryApiConstants.EVENT_TRANSFER_SENT;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_LINE_COUNT;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_FROM_LOCATION_ID;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_TO_LOCATION_ID;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_TRANSFER_ID;
import static com.crateo.inventory.api.InventoryApiConstants.TOPIC_TRANSFER_SENT;
import static com.crateo.inventory.api.InventoryApiConstants.TRANSFER_SENT_VERSION;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code TransferSent}: how it routes and keys its message and the values its constructor refuses.
 */
class TransferSentTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID TRANSFER_ID = Ids.newId();
    private static final UUID FROM_ID = Ids.newId();
    private static final UUID TO_ID = Ids.newId();
    private static final int VALID_COUNT = 2;

    /**
     * Verifies the event is keyed by the transfer and carries its type, version and topic.
     */
    @Test
    void routesByTransfer() {
        TransferSent event = new TransferSent(BUSINESS_ID, TRANSFER_ID, FROM_ID, TO_ID, VALID_COUNT);

        assertThat(event.eventType()).isEqualTo(EVENT_TRANSFER_SENT);
        assertThat(event.eventVersion()).isEqualTo(TRANSFER_SENT_VERSION);
        assertThat(event.aggregateType()).isEqualTo(AGGREGATE_TRANSFER);
        assertThat(event.aggregateId()).isEqualTo(TRANSFER_ID.toString());
        assertThat(event.topic()).isEqualTo(TOPIC_TRANSFER_SENT);
    }

    /**
     * Verifies the smallest valid count is accepted.
     */
    @Test
    void acceptsTheSmallestCount() {
        assertThat(new TransferSent(BUSINESS_ID, TRANSFER_ID, FROM_ID, TO_ID, 1).lineCount()).isEqualTo(1);
    }

    /**
     * Verifies a {@code null} ID, or a count below the smallest, is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidValues() {
        assertValidationFailure(() -> new TransferSent(null, TRANSFER_ID, FROM_ID, TO_ID, VALID_COUNT),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new TransferSent(BUSINESS_ID, null, FROM_ID, TO_ID, VALID_COUNT),
                String.format(MSG_REQUIRED, FIELD_TRANSFER_ID));
        assertValidationFailure(() -> new TransferSent(BUSINESS_ID, TRANSFER_ID, null, TO_ID, VALID_COUNT),
                String.format(MSG_REQUIRED, FIELD_FROM_LOCATION_ID));
        assertValidationFailure(() -> new TransferSent(BUSINESS_ID, TRANSFER_ID, FROM_ID, null, VALID_COUNT),
                String.format(MSG_REQUIRED, FIELD_TO_LOCATION_ID));
        assertValidationFailure(() -> new TransferSent(BUSINESS_ID, TRANSFER_ID, FROM_ID, TO_ID, 0),
                String.format(MSG_AT_LEAST, FIELD_LINE_COUNT, 1, 0));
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
