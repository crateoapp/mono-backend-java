package com.crateo.customer.api.dto.result;

import static com.crateo.customer.api.CustomerApiConstants.FIELD_SUPPLIERS;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code SuppliersResult}: the suppliers it keeps and the argument it refuses.
 */
class SuppliersResultTest {

    private static final SupplierSummary SUPPLIER = new SupplierSummary(Ids.newId(), "Dangote Foods", true);

    /**
     * Verifies the result keeps its suppliers, none included.
     */
    @Test
    void keepsItsSuppliers() {
        assertThat(new SuppliersResult(List.of(SUPPLIER)).suppliers()).containsExactly(SUPPLIER);
        assertThat(new SuppliersResult(List.of()).suppliers()).isEmpty();
    }

    /**
     * Verifies the suppliers are an unmodifiable copy, so changing the caller's list later changes nothing.
     */
    @Test
    void keepsAnUnmodifiableCopy() {
        List<SupplierSummary> given = new ArrayList<>(List.of(SUPPLIER));

        SuppliersResult result = new SuppliersResult(given);
        given.clear();

        assertThat(result.suppliers()).containsExactly(SUPPLIER);
        assertThatThrownBy(() -> result.suppliers().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    /**
     * Verifies a {@code null} list is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullSuppliers() {
        Throwable thrown = catchThrowable(() -> new SuppliersResult(null));

        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(MSG_REQUIRED, FIELD_SUPPLIERS));
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
