package com.crateo.customer.core.model;

import static com.crateo.customer.core.CustomerTestFixtures.VERSION;
import static com.crateo.customer.core.CustomerTestFixtures.assertValidationFailure;
import static com.crateo.customer.core.CustomerTestFixtures.supplierDetails;
import static com.crateo.customer.core.constant.SupplierConstants.FIELD_DETAILS;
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
 * Unit tests for {@code SupplierEdit}: what it keeps and the arguments it refuses.
 */
class SupplierEditTest {

    private static final UUID SUPPLIER_ID = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final long BELOW_MIN_VERSION = MIN_AGGREGATE_VERSION - 1;

    /**
     * Verifies the record keeps its values, and accepts the first version.
     */
    @Test
    void keepsItsValues() {
        SupplierEdit edit = new SupplierEdit(SUPPLIER_ID, MIN_AGGREGATE_VERSION, UPDATED_BY, supplierDetails());

        assertThat(edit.supplierId()).isEqualTo(SUPPLIER_ID);
        assertThat(edit.version()).isEqualTo(MIN_AGGREGATE_VERSION);
        assertThat(edit.updatedBy()).isEqualTo(UPDATED_BY);
        assertThat(edit.details()).isEqualTo(supplierDetails());
    }

    /**
     * Verifies a {@code null} supplier, user or details is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertValidationFailure(() -> new SupplierEdit(null, VERSION, UPDATED_BY, supplierDetails()),
                String.format(MSG_REQUIRED, FIELD_SUPPLIER_ID));
        assertValidationFailure(() -> new SupplierEdit(SUPPLIER_ID, VERSION, null, supplierDetails()),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> new SupplierEdit(SUPPLIER_ID, VERSION, UPDATED_BY, null),
                String.format(MSG_REQUIRED, FIELD_DETAILS));
    }

    /**
     * Verifies a negative version is rejected with {@code MSG_AT_LEAST}.
     */
    @Test
    void rejectsNegativeVersion() {
        assertValidationFailure(() -> new SupplierEdit(SUPPLIER_ID, BELOW_MIN_VERSION, UPDATED_BY, supplierDetails()),
                String.format(MSG_AT_LEAST, FIELD_VERSION, MIN_AGGREGATE_VERSION, BELOW_MIN_VERSION));
    }
}
