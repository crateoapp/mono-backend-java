package com.crateo.order.core.model;

import static com.crateo.order.core.OrderTestFixtures.NOTES;
import static com.crateo.order.core.OrderTestFixtures.assertValidationFailure;
import static com.crateo.order.core.OrderTestFixtures.lineInput;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_LINES;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_PURCHASE_ORDER_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_SUPPLIER_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_LINES;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_LINES;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.id.Ids;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code PurchaseOrderEdit}: what it keeps, its defensive copy of the lines, and the arguments it
 * refuses.
 */
class PurchaseOrderEditTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID ORDER_ID = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final UUID SUPPLIER_ID = Ids.newId();
    private static final long VERSION = 2L;
    private static final long BELOW_MIN_VERSION = MIN_AGGREGATE_VERSION - 1;

    /**
     * Verifies the record keeps its values, and the line list is an unmodifiable copy.
     */
    @Test
    void keepsItsValuesAndCopiesTheLines() {
        List<PurchaseOrderLineInput> lines = new ArrayList<>(List.of(lineInput()));

        PurchaseOrderEdit edit = new PurchaseOrderEdit(BUSINESS_ID, ORDER_ID, VERSION, UPDATED_BY, SUPPLIER_ID, NOTES,
                lines);
        lines.clear();

        assertThat(edit.businessId()).isEqualTo(BUSINESS_ID);
        assertThat(edit.purchaseOrderId()).isEqualTo(ORDER_ID);
        assertThat(edit.version()).isEqualTo(VERSION);
        assertThat(edit.updatedBy()).isEqualTo(UPDATED_BY);
        assertThat(edit.supplierId()).isEqualTo(SUPPLIER_ID);
        assertThat(edit.notes()).isEqualTo(NOTES);
        assertThat(edit.lines()).hasSize(1);
        assertThatThrownBy(() -> edit.lines().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    /**
     * Verifies a {@code null} business, order, user, supplier or line list is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        List<PurchaseOrderLineInput> lines = List.of(lineInput());
        assertValidationFailure(() -> new PurchaseOrderEdit(null, ORDER_ID, VERSION, UPDATED_BY, SUPPLIER_ID, null,
                lines), String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new PurchaseOrderEdit(BUSINESS_ID, null, VERSION, UPDATED_BY, SUPPLIER_ID, null,
                lines), String.format(MSG_REQUIRED, FIELD_PURCHASE_ORDER_ID));
        assertValidationFailure(() -> new PurchaseOrderEdit(BUSINESS_ID, ORDER_ID, VERSION, null, SUPPLIER_ID, null,
                lines), String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> new PurchaseOrderEdit(BUSINESS_ID, ORDER_ID, VERSION, UPDATED_BY, null, null,
                lines), String.format(MSG_REQUIRED, FIELD_SUPPLIER_ID));
        assertValidationFailure(() -> new PurchaseOrderEdit(BUSINESS_ID, ORDER_ID, VERSION, UPDATED_BY, SUPPLIER_ID,
                null, null), String.format(MSG_REQUIRED, FIELD_LINES));
    }

    /**
     * Verifies a negative version is rejected with {@code MSG_AT_LEAST}.
     */
    @Test
    void rejectsANegativeVersion() {
        assertValidationFailure(() -> new PurchaseOrderEdit(BUSINESS_ID, ORDER_ID, BELOW_MIN_VERSION, UPDATED_BY,
                SUPPLIER_ID, null, List.of(lineInput())),
                String.format(MSG_AT_LEAST, FIELD_VERSION, MIN_AGGREGATE_VERSION, BELOW_MIN_VERSION));
    }

    /**
     * Verifies no lines, and more than {@code MAX_LINES}, are rejected with {@code MSG_BETWEEN}.
     */
    @Test
    void limitsTheLineCount() {
        List<PurchaseOrderLineInput> tooMany = Stream.generate(() -> lineInput()).limit(MAX_LINES + 1L).toList();

        assertValidationFailure(() -> new PurchaseOrderEdit(BUSINESS_ID, ORDER_ID, VERSION, UPDATED_BY, SUPPLIER_ID,
                null, List.of()), String.format(MSG_BETWEEN, FIELD_LINES, MIN_LINES, MAX_LINES, 0));
        assertValidationFailure(() -> new PurchaseOrderEdit(BUSINESS_ID, ORDER_ID, VERSION, UPDATED_BY, SUPPLIER_ID,
                null, tooMany), String.format(MSG_BETWEEN, FIELD_LINES, MIN_LINES, MAX_LINES, MAX_LINES + 1));
    }
}
