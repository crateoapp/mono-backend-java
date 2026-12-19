package com.crateo.order.core.model;

import static com.crateo.order.core.OrderTestFixtures.NOTES;
import static com.crateo.order.core.OrderTestFixtures.SUPPLIER_NAME;
import static com.crateo.order.core.OrderTestFixtures.assertValidationFailure;
import static com.crateo.order.core.OrderTestFixtures.resolvedLine;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_LINES;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_SUPPLIER_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_SUPPLIER_NAME;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_LINES;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_SUPPLIER_NAME_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_LINES;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.id.Ids;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code PurchaseOrderDraft}: what it keeps, its defensive copy of the lines, and the values it
 * refuses.
 */
class PurchaseOrderDraftTest {

    private static final UUID SUPPLIER_ID = Ids.newId();
    private static final String FILLER = "a";

    /**
     * Verifies the record keeps its values, with or without notes, and the line list is an unmodifiable copy.
     */
    @Test
    void keepsItsValuesAndCopiesTheLines() {
        List<ResolvedLine> lines = new ArrayList<>(List.of(resolvedLine()));

        PurchaseOrderDraft draft = new PurchaseOrderDraft(SUPPLIER_ID, SUPPLIER_NAME, NOTES, lines);
        lines.clear();

        assertThat(draft.supplierId()).isEqualTo(SUPPLIER_ID);
        assertThat(draft.supplierName()).isEqualTo(SUPPLIER_NAME);
        assertThat(draft.notes()).isEqualTo(NOTES);
        assertThat(draft.lines()).hasSize(1);
        assertThatThrownBy(() -> draft.lines().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThat(new PurchaseOrderDraft(SUPPLIER_ID, SUPPLIER_NAME, null, List.of(resolvedLine())).notes()).isNull();
    }

    /**
     * Verifies a {@code null} supplier or line list is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertValidationFailure(() -> new PurchaseOrderDraft(null, SUPPLIER_NAME, null, List.of(resolvedLine())),
                String.format(MSG_REQUIRED, FIELD_SUPPLIER_ID));
        assertValidationFailure(() -> new PurchaseOrderDraft(SUPPLIER_ID, SUPPLIER_NAME, null, null),
                String.format(MSG_REQUIRED, FIELD_LINES));
    }

    /**
     * Verifies a blank supplier name is rejected with {@code MSG_BLANK}, and one over the limit with
     * {@code MSG_MAX_LENGTH}.
     */
    @Test
    void validatesTheSupplierName() {
        assertValidationFailure(() -> new PurchaseOrderDraft(SUPPLIER_ID, " ", null, List.of(resolvedLine())),
                String.format(MSG_BLANK, FIELD_SUPPLIER_NAME));
        assertValidationFailure(() -> new PurchaseOrderDraft(SUPPLIER_ID,
                StringUtils.repeat(FILLER, MAX_SUPPLIER_NAME_LENGTH + 1), null, List.of(resolvedLine())),
                String.format(MSG_MAX_LENGTH, FIELD_SUPPLIER_NAME, MAX_SUPPLIER_NAME_LENGTH,
                        MAX_SUPPLIER_NAME_LENGTH + 1));
    }

    /**
     * Verifies no lines, and more than {@code MAX_LINES}, are rejected with {@code MSG_BETWEEN}.
     */
    @Test
    void limitsTheLineCount() {
        List<ResolvedLine> tooMany = Stream.generate(() -> resolvedLine()).limit(MAX_LINES + 1L).toList();

        assertValidationFailure(() -> new PurchaseOrderDraft(SUPPLIER_ID, SUPPLIER_NAME, null, List.of()),
                String.format(MSG_BETWEEN, FIELD_LINES, MIN_LINES, MAX_LINES, 0));
        assertValidationFailure(() -> new PurchaseOrderDraft(SUPPLIER_ID, SUPPLIER_NAME, null, tooMany),
                String.format(MSG_BETWEEN, FIELD_LINES, MIN_LINES, MAX_LINES, MAX_LINES + 1));
    }
}
