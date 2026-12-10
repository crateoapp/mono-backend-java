package com.crateo.platform.contracts.response;

import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.CrateoAssertions.assertValidationFailure;
import static com.crateo.platform.contracts.response.ResponseConstants.FIELD_DATA;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ApiResult}: the {@code data} wrapper and its null check.
 */
class ApiResultTest {

    private static final String RESOURCE = "resource";

    /**
     * Verifies {@code of} keeps the resource as {@code data}.
     */
    @Test
    void ofWrapsData() {
        ApiResult<String> result = ApiResult.of(RESOURCE);

        assertThat(result.data()).isEqualTo(RESOURCE);
    }

    /**
     * Verifies a {@code null} resource is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    void rejectsNullData() {
        assertValidationFailure(() -> ApiResult.of(null), String.format(MSG_REQUIRED, FIELD_DATA));
    }
}
