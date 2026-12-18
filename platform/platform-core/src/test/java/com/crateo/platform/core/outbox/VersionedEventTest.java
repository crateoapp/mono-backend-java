package com.crateo.platform.core.outbox;

import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.event;
import static com.crateo.platform.core.testsupport.TestSupport.expectValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Tests {@code VersionedEvent}: it keeps its event and version, and refuses a missing event or a negative version.
 */
class VersionedEventTest {

    private static final long VERSION = 7L;

    /**
     * Verifies the record keeps the event and the version, the lowest version included.
     */
    @Test
    void keepsEventAndVersion() {
        assertThat(new VersionedEvent(event(), VERSION).aggregateVersion()).isEqualTo(VERSION);
        assertThat(new VersionedEvent(event(), MIN_AGGREGATE_VERSION).event()).isEqualTo(event());
    }

    /**
     * Verifies a missing event or a version below the lowest is refused with {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesBadArguments() {
        expectValidationFailure(() -> new VersionedEvent(null, VERSION));
        expectValidationFailure(() -> new VersionedEvent(event(), MIN_AGGREGATE_VERSION - 1));
    }
}
