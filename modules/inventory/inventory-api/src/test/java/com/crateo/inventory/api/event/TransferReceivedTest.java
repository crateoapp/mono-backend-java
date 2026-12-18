package com.crateo.inventory.api.event;

import static com.crateo.inventory.api.InventoryApiConstants.AGGREGATE_TRANSFER;
import static com.crateo.inventory.api.InventoryApiConstants.EVENT_TRANSFER_RECEIVED;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_LINES_WITH_LOSS;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_FROM_LOCATION_ID;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_TO_LOCATION_ID;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_TRANSFER_ID;
import static com.crateo.inventory.api.InventoryApiConstants.TOPIC_TRANSFER_RECEIVED;
import static com.crateo.inventory.api.InventoryApiConstants.TRANSFER_RECEIVED_VERSION;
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
 * Unit tests for {@code TransferReceived}: how it routes and keys its message and the values its constructor refuses.
 */
class TransferReceivedTest {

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
        TransferReceived event = new TransferReceived(BUSINESS_ID, TRANSFER_ID, FROM_ID, TO_ID, VALID_COUNT);

        assertThat(event.eventType()).isEqualTo(EVENT_TRANSFER_RECEIVED);
        assertThat(event.eventVersion()).isEqualTo(TRANSFER_RECEIVED_VERSION);
        assertThat(event.aggregateType()).isEqualTo(AGGREGATE_TRANSFER);
        assertThat(event.aggregateId()).isEqualTo(TRANSFER_ID.toString());
        assertThat(event.topic()).isEqualTo(TOPIC_TRANSFER_RECEIVED);
    }

    /**
     * Verifies the smallest valid count is accepted.
     */
    @Test
    void acceptsTheSmallestCount() {
        assertThat(new TransferReceived(BUSINESS_ID, TRANSFER_ID, FROM_ID, TO_ID, 0).linesWithLoss()).isEqualTo(0);
    }

    /**
     * Verifies a {@code null} ID, or a count below the smallest, is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidValues() {
        assertValidationFailure(() -> new TransferReceived(null, TRANSFER_ID, FROM_ID, TO_ID, VALID_COUNT),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new TransferReceived(BUSINESS_ID, null, FROM_ID, TO_ID, VALID_COUNT),
                String.format(MSG_REQUIRED, FIELD_TRANSFER_ID));
        assertValidationFailure(() -> new TransferReceived(BUSINESS_ID, TRANSFER_ID, null, TO_ID, VALID_COUNT),
                String.format(MSG_REQUIRED, FIELD_FROM_LOCATION_ID));
        assertValidationFailure(() -> new TransferReceived(BUSINESS_ID, TRANSFER_ID, FROM_ID, null, VALID_COUNT),
                String.format(MSG_REQUIRED, FIELD_TO_LOCATION_ID));
        assertValidationFailure(() -> new TransferReceived(BUSINESS_ID, TRANSFER_ID, FROM_ID, TO_ID, -1),
                String.format(MSG_AT_LEAST, FIELD_LINES_WITH_LOSS, 0, -1));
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
