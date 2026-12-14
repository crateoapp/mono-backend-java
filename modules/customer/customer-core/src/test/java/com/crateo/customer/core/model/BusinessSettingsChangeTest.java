package com.crateo.customer.core.model;

import static com.crateo.customer.core.CustomerTestFixtures.SETTINGS;
import static com.crateo.customer.core.CustomerTestFixtures.VERSION;
import static com.crateo.customer.core.CustomerTestFixtures.assertValidationFailure;
import static com.crateo.customer.core.constant.BusinessConstants.FIELD_SETTINGS;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code BusinessSettingsChange}: the arguments its constructor refuses.
 */
class BusinessSettingsChangeTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final long BELOW_MIN_VERSION = MIN_AGGREGATE_VERSION - 1;

    /**
     * Verifies a change at the first version is accepted.
     */
    @Test
    void acceptsTheFirstVersion() {
        BusinessSettingsChange change =
                new BusinessSettingsChange(BUSINESS_ID, MIN_AGGREGATE_VERSION, UPDATED_BY, SETTINGS);

        assertThat(change.version()).isEqualTo(MIN_AGGREGATE_VERSION);
    }

    /**
     * Verifies a {@code null} business, user or settings is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertValidationFailure(() -> new BusinessSettingsChange(null, VERSION, UPDATED_BY, SETTINGS),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new BusinessSettingsChange(BUSINESS_ID, VERSION, null, SETTINGS),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> new BusinessSettingsChange(BUSINESS_ID, VERSION, UPDATED_BY, null),
                String.format(MSG_REQUIRED, FIELD_SETTINGS));
    }

    /**
     * Verifies a negative version is rejected with {@code MSG_AT_LEAST}.
     */
    @Test
    void rejectsNegativeVersion() {
        assertValidationFailure(() -> new BusinessSettingsChange(BUSINESS_ID, BELOW_MIN_VERSION, UPDATED_BY, SETTINGS),
                String.format(MSG_AT_LEAST, FIELD_VERSION, MIN_AGGREGATE_VERSION, BELOW_MIN_VERSION));
    }
}
