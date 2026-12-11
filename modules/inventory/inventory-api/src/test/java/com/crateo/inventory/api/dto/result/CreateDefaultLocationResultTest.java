package com.crateo.inventory.api.dto.result;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code CreateDefaultLocationResult}.
 */
class CreateDefaultLocationResultTest {

    /**
     * Verifies the result keeps its location ID.
     */
    @Test
    void keepsLocationId() {
        UUID locationId = Ids.newId();

        assertThat(new CreateDefaultLocationResult(locationId).locationId()).isEqualTo(locationId);
    }

    /**
     * Verifies a {@code null} location ID is rejected with {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullLocationId() {
        Throwable thrown = catchThrowable(() -> new CreateDefaultLocationResult(null));

        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(MSG_REQUIRED, FIELD_LOCATION_ID));
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
