package com.crateo.platform.contracts.error;

import static com.crateo.platform.contracts.error.ErrorConstants.COMMON_MODULE;
import static com.crateo.platform.contracts.error.ErrorConstants.ERROR_CODE_SEPARATOR;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_BAD_REQUEST;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_CONFLICT;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_FORBIDDEN;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_INTERNAL_SERVER_ERROR;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_METHOD_NOT_ALLOWED;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_NOT_ACCEPTABLE;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_NOT_FOUND;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_SERVICE_UNAVAILABLE;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_TOO_MANY_REQUESTS;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_UNAUTHORIZED;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_UNPROCESSABLE_CONTENT;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_UNSUPPORTED_MEDIA_TYPE;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Unit tests for {@code ErrorCode} and {@code CommonErrorCode}: the {@code MODULE_REASON} code format and the
 * HTTP status each common code maps to.
 */
class ErrorCodeTest {

    private static final String INVENTORY_MODULE = "INVENTORY";
    private static final String UPPER_SNAKE_CASE = "[A-Z]+(?:_[A-Z]+)*";

    /**
     * A module-specific code, as a module's {@code -api} would declare it.
     */
    private enum InventoryErrorCode implements ErrorCode {
        INSUFFICIENT_STOCK;

        @Override
        public String module() {
            return INVENTORY_MODULE;
        }

        @Override
        public int httpStatus() {
            return HTTP_CONFLICT;
        }
    }

    /**
     * Verifies every {@code CommonErrorCode} is {@code COMMON_} plus its name, in upper snake case.
     *
     * @param errorCode the code under test
     */
    @ParameterizedTest
    @EnumSource(CommonErrorCode.class)
    void commonCodesArePrefixedWithCommonModule(CommonErrorCode errorCode) {
        assertThat(errorCode.module()).isEqualTo(COMMON_MODULE);
        assertThat(errorCode.code())
                .isEqualTo(COMMON_MODULE + ERROR_CODE_SEPARATOR + errorCode.name())
                .matches(UPPER_SNAKE_CASE);
    }

    /**
     * Verifies a module-specific code uses the module as its prefix, e.g. {@code INVENTORY_INSUFFICIENT_STOCK}.
     */
    @Test
    void moduleCodesArePrefixedWithTheirModule() {
        assertThat(InventoryErrorCode.INSUFFICIENT_STOCK.code())
                .isEqualTo(INVENTORY_MODULE + ERROR_CODE_SEPARATOR + InventoryErrorCode.INSUFFICIENT_STOCK.name());
    }

    /**
     * Verifies each {@code CommonErrorCode} maps to its documented HTTP status.
     *
     * @param errorCode  the code under test
     * @param httpStatus the expected status
     */
    @ParameterizedTest
    @MethodSource("expectedStatuses")
    void commonCodesMapToHttpStatus(CommonErrorCode errorCode, int httpStatus) {
        assertThat(errorCode.httpStatus()).isEqualTo(httpStatus);
    }

    /**
     * Lists every {@code CommonErrorCode} with its expected HTTP status.
     *
     * @return pairs of code and status
     */
    static Stream<Arguments> expectedStatuses() {
        return Stream.of(
                Arguments.of(CommonErrorCode.VALIDATION_FAILED, HTTP_BAD_REQUEST),
                Arguments.of(CommonErrorCode.UNAUTHENTICATED, HTTP_UNAUTHORIZED),
                Arguments.of(CommonErrorCode.FORBIDDEN, HTTP_FORBIDDEN),
                Arguments.of(CommonErrorCode.NOT_FOUND, HTTP_NOT_FOUND),
                Arguments.of(CommonErrorCode.METHOD_NOT_ALLOWED, HTTP_METHOD_NOT_ALLOWED),
                Arguments.of(CommonErrorCode.NOT_ACCEPTABLE, HTTP_NOT_ACCEPTABLE),
                Arguments.of(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE, HTTP_UNSUPPORTED_MEDIA_TYPE),
                Arguments.of(CommonErrorCode.CONFLICT, HTTP_CONFLICT),
                Arguments.of(CommonErrorCode.IDEMPOTENCY_KEY_REUSED, HTTP_CONFLICT),
                Arguments.of(CommonErrorCode.CURRENCY_MISMATCH, HTTP_UNPROCESSABLE_CONTENT),
                Arguments.of(CommonErrorCode.RATE_LIMITED, HTTP_TOO_MANY_REQUESTS),
                Arguments.of(CommonErrorCode.INTERNAL_ERROR, HTTP_INTERNAL_SERVER_ERROR),
                Arguments.of(CommonErrorCode.MODULE_UNAVAILABLE, HTTP_SERVICE_UNAVAILABLE));
    }

    /**
     * Verifies {@code expectedStatuses} covers every {@code CommonErrorCode}, so a new code cannot ship untested.
     */
    @Test
    void everyCommonCodeHasAnExpectedStatus() {
        assertThat(expectedStatuses().map(arguments -> arguments.get()[0]))
                .containsExactlyInAnyOrder((Object[]) CommonErrorCode.values());
    }
}
