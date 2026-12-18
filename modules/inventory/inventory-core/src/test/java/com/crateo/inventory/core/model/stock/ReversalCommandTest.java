package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.StockTestFixtures.LONG_REASON_CHARACTER;
import static com.crateo.inventory.core.StockTestFixtures.REASON;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_MOVEMENT_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_REASON;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_REASON_LENGTH;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ReversalCommand}: the arguments its constructor refuses and the optional reason.
 */
class ReversalCommandTest {

    private static final UUID LOCATION_ID = Ids.newId();
    private static final UUID MOVEMENT_ID = Ids.newId();
    private static final UUID USER_ID = Ids.newId();
    private static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());
    private static final String TOO_LONG_REASON = LONG_REASON_CHARACTER.repeat(MAX_REASON_LENGTH + 1);

    /**
     * Verifies a reason is optional.
     */
    @Test
    void acceptsAMissingReason() {
        assertThat(new ReversalCommand(LOCATION_ID, MOVEMENT_ID, USER_ID, KEY, null).reason()).isNull();
        assertThat(new ReversalCommand(LOCATION_ID, MOVEMENT_ID, USER_ID, KEY, REASON).reason()).isEqualTo(REASON);
    }

    /**
     * Verifies a {@code null} ID or key, or a too long reason, is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new ReversalCommand(null, MOVEMENT_ID, USER_ID, KEY, REASON),
                String.format(MSG_REQUIRED, FIELD_LOCATION_ID));
        assertValidationFailure(() -> new ReversalCommand(LOCATION_ID, null, USER_ID, KEY, REASON),
                String.format(MSG_REQUIRED, FIELD_MOVEMENT_ID));
        assertValidationFailure(() -> new ReversalCommand(LOCATION_ID, MOVEMENT_ID, null, KEY, REASON),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new ReversalCommand(LOCATION_ID, MOVEMENT_ID, USER_ID, null, REASON),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
        assertValidationFailure(() -> new ReversalCommand(LOCATION_ID, MOVEMENT_ID, USER_ID, KEY, TOO_LONG_REASON),
                String.format(MSG_MAX_LENGTH, FIELD_REASON, MAX_REASON_LENGTH, TOO_LONG_REASON.length()));
    }
}
