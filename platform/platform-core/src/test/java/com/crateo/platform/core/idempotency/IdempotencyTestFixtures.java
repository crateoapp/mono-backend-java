package com.crateo.platform.core.idempotency;

import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

/**
 * Shared values for the idempotency unit tests: a fixed clock, a sample command and its result.
 */
final class IdempotencyTestFixtures {

    static final String MODULE = "inventory";
    static final Instant NOW = Instant.parse("2026-12-08T09:14:03.120Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    static final String OPERATION = "inventory.issue-stock";
    static final IdempotencyKey KEY = IdempotencyKey.of("0193f1c2-invoice");
    static final String LOCATION = "lagos-main";
    static final String PRODUCT = "rice-50kg";
    static final long QUANTITY = 12L;
    static final UUID MOVEMENT_ID = UUID.fromString("0193f1c2-0000-7000-8000-000000000001");
    static final int SHA_256_BYTES = 32;
    static final String BLANK = "   ";

    /**
     * Not instantiable.
     */
    private IdempotencyTestFixtures() {
    }

    /**
     * Returns a sample command.
     *
     * @return the command
     */
    static IssueStock request() {
        return new IssueStock(LOCATION, Map.of(PRODUCT, QUANTITY));
    }

    /**
     * Returns a sample result.
     *
     * @return the result
     */
    static Issued result() {
        return new Issued(MOVEMENT_ID, QUANTITY);
    }

    /**
     * A sample command, with a map so key order matters for hashing.
     *
     * @param location the location
     * @param lines    quantity per product
     */
    record IssueStock(String location, Map<String, Long> lines) {
    }

    /**
     * A sample result.
     *
     * @param movementId the posted movement
     * @param quantity   the quantity issued
     */
    record Issued(UUID movementId, long quantity) {
    }
}
