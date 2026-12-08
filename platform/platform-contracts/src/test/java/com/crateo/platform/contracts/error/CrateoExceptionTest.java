package com.crateo.platform.contracts.error;

import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_SERVICE_UNAVAILABLE;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code CrateoException} and {@code ModuleCallException}: the error code, detail and cause they carry.
 */
class CrateoExceptionTest {

    private static final String DETAIL = "Order not found";
    private static final String CAUSE_MESSAGE = "connection reset";

    /**
     * Verifies the two-argument constructor keeps {@code errorCode} and {@code detail} and has no cause.
     */
    @Test
    void keepsErrorCodeAndDetail() {
        CrateoException exception = new CrateoException(CommonErrorCode.NOT_FOUND, DETAIL);

        assertThat(exception.errorCode()).isEqualTo(CommonErrorCode.NOT_FOUND);
        assertThat(exception).hasMessage(DETAIL).hasNoCause();
    }

    /**
     * Verifies the three-argument constructor preserves the original {@code cause}.
     */
    @Test
    void preservesCause() {
        IllegalStateException cause = new IllegalStateException(CAUSE_MESSAGE);

        CrateoException exception = new CrateoException(CommonErrorCode.INTERNAL_ERROR, DETAIL, cause);

        assertThat(exception.errorCode()).isEqualTo(CommonErrorCode.INTERNAL_ERROR);
        assertThat(exception).hasMessage(DETAIL).hasCause(cause);
    }

    /**
     * Verifies {@code ModuleCallException} always reports {@code COMMON_MODULE_UNAVAILABLE} (503) and keeps its cause.
     */
    @Test
    void moduleCallExceptionIsModuleUnavailable() {
        IllegalStateException cause = new IllegalStateException(CAUSE_MESSAGE);

        ModuleCallException exception = new ModuleCallException(DETAIL, cause);

        assertThat(exception.errorCode()).isEqualTo(CommonErrorCode.MODULE_UNAVAILABLE);
        assertThat(exception.errorCode().httpStatus()).isEqualTo(HTTP_SERVICE_UNAVAILABLE);
        assertThat(exception).isInstanceOf(CrateoException.class).hasMessage(DETAIL).hasCause(cause);
    }
}
