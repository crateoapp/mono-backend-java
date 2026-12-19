package com.crateo.customer.core.model;

import static com.crateo.customer.core.CustomerTestFixtures.assertValidationFailure;
import static com.crateo.customer.core.CustomerTestFixtures.supplierDetails;
import static com.crateo.customer.core.constant.SupplierConstants.FIELD_DETAILS;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code NewSupplier}: what it keeps and the arguments it refuses.
 */
class NewSupplierTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID CREATED_BY = Ids.newId();

    /**
     * Verifies the record keeps its business, user and details.
     */
    @Test
    void keepsItsValues() {
        NewSupplier newSupplier = new NewSupplier(BUSINESS_ID, CREATED_BY, supplierDetails());

        assertThat(newSupplier.businessId()).isEqualTo(BUSINESS_ID);
        assertThat(newSupplier.createdBy()).isEqualTo(CREATED_BY);
        assertThat(newSupplier.details()).isEqualTo(supplierDetails());
    }

    /**
     * Verifies a {@code null} business, user or details is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertValidationFailure(() -> new NewSupplier(null, CREATED_BY, supplierDetails()),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new NewSupplier(BUSINESS_ID, null, supplierDetails()),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new NewSupplier(BUSINESS_ID, CREATED_BY, null),
                String.format(MSG_REQUIRED, FIELD_DETAILS));
    }
}
