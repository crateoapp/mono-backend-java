package com.crateo.customer.api.dto.result;

import static com.crateo.customer.api.CustomerApiConstants.FIELD_ID;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code SupplierSummary}: what it keeps and the arguments it refuses.
 */
class SupplierSummaryTest {

    private static final UUID ID = Ids.newId();
    private static final String NAME = "Dangote Foods";

    /**
     * Verifies the summary keeps its ID, name and state, active or not.
     */
    @Test
    void keepsItsValues() {
        SupplierSummary active = new SupplierSummary(ID, NAME, true);
        SupplierSummary inactive = new SupplierSummary(ID, NAME, false);

        assertThat(active.id()).isEqualTo(ID);
        assertThat(active.name()).isEqualTo(NAME);
        assertThat(active.active()).isTrue();
        assertThat(inactive.active()).isFalse();
    }

    /**
     * Verifies a {@code null} ID is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullId() {
        assertFailure(catchThrowable(() -> new SupplierSummary(null, NAME, true)),
                String.format(MSG_REQUIRED, FIELD_ID));
    }

    /**
     * Verifies a {@code null}, empty or blank name is rejected with {@code MSG_BLANK}.
     *
     * @param name the name
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void rejectsBlankName(String name) {
        assertFailure(catchThrowable(() -> new SupplierSummary(ID, name, true)), String.format(MSG_BLANK, FIELD_NAME));
    }

    /**
     * Asserts {@code thrown} is a {@code CrateoException} with {@code COMMON_VALIDATION_FAILED} and {@code detail}.
     *
     * @param thrown what the call threw
     * @param detail the expected message
     */
    private static void assertFailure(Throwable thrown, String detail) {
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
