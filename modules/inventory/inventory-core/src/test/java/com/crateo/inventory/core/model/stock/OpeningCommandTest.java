package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_LINES;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_OPENING_LINES;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code OpeningCommand}: the arguments its constructor refuses and the line limits it accepts.
 */
class OpeningCommandTest {

    private static final UUID LOCATION_ID = Ids.newId();
    private static final UUID USER_ID = Ids.newId();
    private static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());
    private static final long COST = 25_000L;
    private static final int NO_LINES = 0;

    /**
     * Verifies one line and the most lines allowed are accepted.
     */
    @Test
    void acceptsTheLineLimits() {
        assertThat(new OpeningCommand(LOCATION_ID, USER_ID, KEY, lines(1)).lines()).hasSize(1);
        assertThat(new OpeningCommand(LOCATION_ID, USER_ID, KEY, lines(MAX_OPENING_LINES)).lines())
                .hasSize(MAX_OPENING_LINES);
    }

    /**
     * Verifies a {@code null} location, user, key or lines, no line, or too many lines is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new OpeningCommand(null, USER_ID, KEY, lines(1)),
                String.format(MSG_REQUIRED, FIELD_LOCATION_ID));
        assertValidationFailure(() -> new OpeningCommand(LOCATION_ID, null, KEY, lines(1)),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new OpeningCommand(LOCATION_ID, USER_ID, null, lines(1)),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
        assertValidationFailure(() -> new OpeningCommand(LOCATION_ID, USER_ID, KEY, null),
                String.format(MSG_REQUIRED, FIELD_LINES));
        assertValidationFailure(() -> new OpeningCommand(LOCATION_ID, USER_ID, KEY, List.of()),
                String.format(MSG_BETWEEN, FIELD_LINES, 1, MAX_OPENING_LINES, NO_LINES));
        assertValidationFailure(() -> new OpeningCommand(LOCATION_ID, USER_ID, KEY, lines(MAX_OPENING_LINES + 1)),
                String.format(MSG_BETWEEN, FIELD_LINES, 1, MAX_OPENING_LINES, MAX_OPENING_LINES + 1));
    }

    /**
     * Builds {@code count} valid lines.
     *
     * @param count how many
     * @return the lines
     */
    private static List<OpeningLine> lines(int count) {
        return Collections.nCopies(count, new OpeningLine(Ids.newId(), Ids.newId(), QTY, COST));
    }
}
