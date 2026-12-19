package com.crateo.order.core.model;

import static com.crateo.order.core.OrderTestFixtures.NOTES;
import static com.crateo.order.core.OrderTestFixtures.assertValidationFailure;
import static com.crateo.order.core.OrderTestFixtures.lineInput;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_LINES;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_SUPPLIER_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_LINES;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_LINES;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code NewPurchaseOrder}: what it keeps, its defensive copy of the lines, and the arguments it
 * refuses.
 */
class NewPurchaseOrderTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID CREATED_BY = Ids.newId();
    private static final UUID SUPPLIER_ID = Ids.newId();
    private static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());

    /**
     * Verifies the record keeps its values, and the line list is an unmodifiable copy.
     */
    @Test
    void keepsItsValuesAndCopiesTheLines() {
        List<PurchaseOrderLineInput> lines = new ArrayList<>(List.of(lineInput()));

        NewPurchaseOrder order = new NewPurchaseOrder(BUSINESS_ID, CREATED_BY, KEY, SUPPLIER_ID, NOTES, lines);
        lines.clear();

        assertThat(order.businessId()).isEqualTo(BUSINESS_ID);
        assertThat(order.createdBy()).isEqualTo(CREATED_BY);
        assertThat(order.idempotencyKey()).isEqualTo(KEY);
        assertThat(order.supplierId()).isEqualTo(SUPPLIER_ID);
        assertThat(order.notes()).isEqualTo(NOTES);
        assertThat(order.lines()).hasSize(1);
        assertThatThrownBy(() -> order.lines().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    /**
     * Verifies {@code notes} may be {@code null}.
     */
    @Test
    void allowsNoNotes() {
        assertThat(new NewPurchaseOrder(BUSINESS_ID, CREATED_BY, KEY, SUPPLIER_ID, null, List.of(lineInput()))
                .notes()).isNull();
    }

    /**
     * Verifies a {@code null} business, user, key, supplier or line list is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        List<PurchaseOrderLineInput> lines = List.of(lineInput());
        assertValidationFailure(() -> new NewPurchaseOrder(null, CREATED_BY, KEY, SUPPLIER_ID, null, lines),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new NewPurchaseOrder(BUSINESS_ID, null, KEY, SUPPLIER_ID, null, lines),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new NewPurchaseOrder(BUSINESS_ID, CREATED_BY, null, SUPPLIER_ID, null, lines),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
        assertValidationFailure(() -> new NewPurchaseOrder(BUSINESS_ID, CREATED_BY, KEY, null, null, lines),
                String.format(MSG_REQUIRED, FIELD_SUPPLIER_ID));
        assertValidationFailure(() -> new NewPurchaseOrder(BUSINESS_ID, CREATED_BY, KEY, SUPPLIER_ID, null, null),
                String.format(MSG_REQUIRED, FIELD_LINES));
    }

    /**
     * Verifies no lines, and more than {@code MAX_LINES}, are rejected with {@code MSG_BETWEEN}; exactly
     * {@code MAX_LINES} passes.
     */
    @Test
    void limitsTheLineCount() {
        List<PurchaseOrderLineInput> tooMany = Stream.generate(() -> lineInput()).limit(MAX_LINES + 1L).toList();
        List<PurchaseOrderLineInput> most = tooMany.subList(0, MAX_LINES);

        assertValidationFailure(() -> new NewPurchaseOrder(BUSINESS_ID, CREATED_BY, KEY, SUPPLIER_ID, null,
                List.of()), String.format(MSG_BETWEEN, FIELD_LINES, MIN_LINES, MAX_LINES, 0));
        assertValidationFailure(() -> new NewPurchaseOrder(BUSINESS_ID, CREATED_BY, KEY, SUPPLIER_ID, null,
                tooMany), String.format(MSG_BETWEEN, FIELD_LINES, MIN_LINES, MAX_LINES, MAX_LINES + 1));
        assertThat(new NewPurchaseOrder(BUSINESS_ID, CREATED_BY, KEY, SUPPLIER_ID, null, most).lines())
                .hasSize(MAX_LINES);
    }
}
