package com.crateo.customer.core.model;

import static com.crateo.customer.core.CustomerTestFixtures.VERSION;
import static com.crateo.customer.core.CustomerTestFixtures.assertValidationFailure;
import static com.crateo.customer.core.constant.SupplierConstants.FIELD_SUPPLIER_ID;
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
 * Unit tests for {@code SupplierStatusChange}: what it keeps and the arguments it refuses.
 */
class SupplierStatusChangeTest {

    private static final UUID SUPPLIER_ID = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final long BELOW_MIN_VERSION = MIN_AGGREGATE_VERSION - 1;

    /**
     * Verifies the record keeps its values, and accepts the first version.
     */
    @Test
    void keepsItsValues() {
        SupplierStatusChange change = new SupplierStatusChange(SUPPLIER_ID, MIN_AGGREGATE_VERSION, UPDATED_BY, false);

        assertThat(change.supplierId()).isEqualTo(SUPPLIER_ID);
        assertThat(change.version()).isEqualTo(MIN_AGGREGATE_VERSION);
        assertThat(change.updatedBy()).isEqualTo(UPDATED_BY);
        assertThat(change.active()).isFalse();
    }

    /**
     * Verifies a {@code null} supplier or user is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertValidationFailure(() -> new SupplierStatusChange(null, VERSION, UPDATED_BY, true),
                String.format(MSG_REQUIRED, FIELD_SUPPLIER_ID));
        assertValidationFailure(() -> new SupplierStatusChange(SUPPLIER_ID, VERSION, null, true),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
    }

    /**
     * Verifies a negative version is rejected with {@code MSG_AT_LEAST}.
     */
    @Test
    void rejectsNegativeVersion() {
        assertValidationFailure(() -> new SupplierStatusChange(SUPPLIER_ID, BELOW_MIN_VERSION, UPDATED_BY, true),
                String.format(MSG_AT_LEAST, FIELD_VERSION, MIN_AGGREGATE_VERSION, BELOW_MIN_VERSION));
    }
}
