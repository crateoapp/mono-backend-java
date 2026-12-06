package com.crateo.platform.contracts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.error.ErrorCode;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

/**
 * Shared assertions for {@code CrateoException} failures, so every test checks the error code and the
 * client-visible detail the same way.
 */
public final class CrateoAssertions {

    /**
     * Not instantiable.
     */
    private CrateoAssertions() {
    }

    /**
     * Asserts that {@code call} throws a {@code CrateoException} with {@code errorCode} and exactly {@code detail}.
     *
     * @param call      the code under test
     * @param errorCode the expected error code
     * @param detail    the expected client-visible detail
     * @return the thrown exception, for further assertions such as its cause
     */
    public static CrateoException assertCrateoFailure(ThrowingCallable call, ErrorCode errorCode, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        CrateoException exception = (CrateoException) thrown;
        assertThat(exception.errorCode()).isEqualTo(errorCode);
        return exception;
    }

    /**
     * Asserts that {@code call} throws a {@code CrateoException} with {@code COMMON_VALIDATION_FAILED} and
     * exactly {@code detail}.
     *
     * @param call   the code under test
     * @param detail the expected client-visible detail
     * @return the thrown exception, for further assertions such as its cause
     */
    public static CrateoException assertValidationFailure(ThrowingCallable call, String detail) {
        return assertCrateoFailure(call, CommonErrorCode.VALIDATION_FAILED, detail);
    }
}
