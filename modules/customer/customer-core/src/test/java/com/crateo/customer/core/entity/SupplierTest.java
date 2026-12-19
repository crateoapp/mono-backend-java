package com.crateo.customer.core.entity;

import static com.crateo.customer.core.CustomerTestFixtures.NOW;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_ADDRESS;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_EMAIL;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NOTES;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_PHONE;
import static com.crateo.customer.core.CustomerTestFixtures.TIN;
import static com.crateo.customer.core.CustomerTestFixtures.assertValidationFailure;
import static com.crateo.customer.core.CustomerTestFixtures.supplierDetails;
import static com.crateo.customer.core.constant.SupplierConstants.FIELD_DETAILS;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.customer.core.model.SupplierDetails;
import com.crateo.platform.contracts.id.Ids;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the {@code Supplier} entity: what the constructor stores, what the changes do, and the arguments
 * they refuse.
 */
class SupplierTest {

    private static final UUID ID = Ids.newId();
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID CREATED_BY = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final Instant LATER = NOW.plusSeconds(60);
    private static final String OTHER_NAME = "Olam Nigeria";
    private static final long NEW_VERSION = 0L;

    /**
     * Verifies a new supplier holds its IDs and every detail, is active, and has both timestamps at creation time.
     */
    @Test
    void storesWhatItIsGiven() {
        Supplier supplier = new Supplier(ID, NOW, CREATED_BY, BUSINESS_ID, supplierDetails());

        assertThat(supplier.getId()).isEqualTo(ID);
        assertThat(supplier.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(supplier.getName()).isEqualTo(SUPPLIER_NAME);
        assertThat(supplier.getPhone()).isEqualTo(SUPPLIER_PHONE);
        assertThat(supplier.getEmail()).isEqualTo(SUPPLIER_EMAIL);
        assertThat(supplier.getAddress()).isEqualTo(SUPPLIER_ADDRESS);
        assertThat(supplier.getTin()).isEqualTo(TIN);
        assertThat(supplier.getNotes()).isEqualTo(SUPPLIER_NOTES);
        assertThat(supplier.isActive()).isTrue();
        assertThat(supplier.getCreatedBy()).isEqualTo(CREATED_BY);
        assertThat(supplier.getCreatedAt()).isEqualTo(NOW);
        assertThat(supplier.getUpdatedAt()).isEqualTo(NOW);
        assertThat(supplier.getUpdatedBy()).isNull();
        assertThat(supplier.getVersion()).isEqualTo(NEW_VERSION);
        assertThat(supplier.isNew()).isTrue();
    }

    /**
     * Verifies a {@code null} ID, time, creator, business or details is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        SupplierDetails details = supplierDetails();

        assertValidationFailure(() -> new Supplier(null, NOW, CREATED_BY, BUSINESS_ID, details),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new Supplier(ID, null, CREATED_BY, BUSINESS_ID, details),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertValidationFailure(() -> new Supplier(ID, NOW, null, BUSINESS_ID, details),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new Supplier(ID, NOW, CREATED_BY, null, details),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new Supplier(ID, NOW, CREATED_BY, BUSINESS_ID, null),
                String.format(MSG_REQUIRED, FIELD_DETAILS));
    }

    /**
     * Verifies {@code changeDetails} replaces every detail, so a value left out is removed, and records the user and
     * time.
     */
    @Test
    void changeDetailsReplacesEveryDetail() {
        Supplier supplier = new Supplier(ID, NOW, CREATED_BY, BUSINESS_ID, supplierDetails());

        supplier.changeDetails(new SupplierDetails(OTHER_NAME, null, null, null, null, null), UPDATED_BY, LATER);

        assertThat(supplier.getName()).isEqualTo(OTHER_NAME);
        assertThat(supplier.getPhone()).isNull();
        assertThat(supplier.getEmail()).isNull();
        assertThat(supplier.getAddress()).isNull();
        assertThat(supplier.getTin()).isNull();
        assertThat(supplier.getNotes()).isNull();
        assertThat(supplier.getUpdatedBy()).isEqualTo(UPDATED_BY);
        assertThat(supplier.getUpdatedAt()).isEqualTo(LATER);
        assertThat(supplier.getCreatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies {@code changeDetails} rejects a {@code null} argument and leaves the supplier as it was.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void changeDetailsRejectsNullArguments() {
        Supplier supplier = new Supplier(ID, NOW, CREATED_BY, BUSINESS_ID, supplierDetails());
        SupplierDetails other = new SupplierDetails(OTHER_NAME, null, null, null, null, null);

        assertValidationFailure(() -> supplier.changeDetails(null, UPDATED_BY, LATER),
                String.format(MSG_REQUIRED, FIELD_DETAILS));
        assertValidationFailure(() -> supplier.changeDetails(other, null, LATER),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> supplier.changeDetails(other, UPDATED_BY, null),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertThat(supplier.getName()).isEqualTo(SUPPLIER_NAME);
        assertThat(supplier.getUpdatedBy()).isNull();
    }

    /**
     * Verifies {@code changeActive} deactivates and reactivates the supplier, recording the user and time each time.
     */
    @Test
    void changeActiveTogglesTheSupplier() {
        Supplier supplier = new Supplier(ID, NOW, CREATED_BY, BUSINESS_ID, supplierDetails());

        supplier.changeActive(false, UPDATED_BY, LATER);
        assertThat(supplier.isActive()).isFalse();
        assertThat(supplier.getUpdatedBy()).isEqualTo(UPDATED_BY);
        assertThat(supplier.getUpdatedAt()).isEqualTo(LATER);

        supplier.changeActive(true, CREATED_BY, NOW);
        assertThat(supplier.isActive()).isTrue();
        assertThat(supplier.getUpdatedBy()).isEqualTo(CREATED_BY);
    }

    /**
     * Verifies {@code changeActive} rejects a {@code null} user or time and leaves the supplier active.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void changeActiveRejectsNullArguments() {
        Supplier supplier = new Supplier(ID, NOW, CREATED_BY, BUSINESS_ID, supplierDetails());

        assertValidationFailure(() -> supplier.changeActive(false, null, LATER),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> supplier.changeActive(false, UPDATED_BY, null),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertThat(supplier.isActive()).isTrue();
    }
}
