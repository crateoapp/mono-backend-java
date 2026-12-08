package com.crateo.platform.core.web;

import static com.crateo.platform.core.CoreConstants.MDC_TRACE_ID;
import static com.crateo.platform.core.web.ProblemConstants.PROBLEM_CODE;
import static com.crateo.platform.core.web.ProblemConstants.PROBLEM_ERRORS;
import static com.crateo.platform.core.web.ProblemConstants.PROBLEM_TRACE_ID;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.error.CommonErrorCode;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

/**
 * Unit tests for {@code Problems}: the common response shape, the status-to-code mapping and its fallbacks, and the
 * {@code traceId} taken from the logging context.
 */
class ProblemsTest {

    private static final String DETAIL = "Product already exists";
    private static final String PATH = "/api/v1/inventory/products";
    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";

    /**
     * Clears the logging context, so a {@code traceId} never leaks into another test.
     */
    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    /**
     * Verifies {@code of} takes the status and {@code code} from the error code and keeps the detail.
     */
    @Test
    void ofUsesErrorCodeStatusAndCode() {
        ProblemDetail problem = Problems.of(CommonErrorCode.CONFLICT, DETAIL);

        assertThat(problem.getStatus()).isEqualTo(CommonErrorCode.CONFLICT.httpStatus());
        assertThat(problem.getDetail()).isEqualTo(DETAIL);
        assertThat(problem.getProperties()).containsEntry(PROBLEM_CODE, CommonErrorCode.CONFLICT.code());
    }

    /**
     * Verifies each listed status maps to its own common code.
     *
     * @param errorCode a code that is listed for its status
     */
    @ParameterizedTest
    @EnumSource(value = CommonErrorCode.class, names = {"VALIDATION_FAILED", "UNAUTHENTICATED", "FORBIDDEN",
            "NOT_FOUND", "METHOD_NOT_ALLOWED", "NOT_ACCEPTABLE", "CONFLICT", "UNSUPPORTED_MEDIA_TYPE", "RATE_LIMITED",
            "INTERNAL_ERROR", "MODULE_UNAVAILABLE"})
    void codeForMapsListedStatus(CommonErrorCode errorCode) {
        assertThat(Problems.codeFor(HttpStatusCode.valueOf(errorCode.httpStatus()))).isEqualTo(errorCode);
    }

    /**
     * Verifies an unlisted client-error status falls back to {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    void codeForUnlistedClientErrorIsValidationFailed() {
        assertThat(Problems.codeFor(HttpStatus.PAYLOAD_TOO_LARGE)).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }

    /**
     * Verifies an unlisted server-error status falls back to {@code COMMON_INTERNAL_ERROR}.
     */
    @Test
    void codeForUnlistedServerErrorIsInternalError() {
        assertThat(Problems.codeFor(HttpStatus.BAD_GATEWAY)).isEqualTo(CommonErrorCode.INTERNAL_ERROR);
    }

    /**
     * Verifies {@code respond} sets {@code instance} to the request path, keeps the problem's status and existing
     * {@code code}, and adds no {@code traceId} when tracing is off.
     */
    @Test
    void respondCompletesProblemForRequest() {
        ResponseEntity<ProblemDetail> response = Problems.respond(Problems.of(CommonErrorCode.CONFLICT, DETAIL), PATH);

        ProblemDetail body = response.getBody();
        assertThat(response.getStatusCode().value()).isEqualTo(CommonErrorCode.CONFLICT.httpStatus());
        assertThat(body).isNotNull();
        assertThat(body.getInstance()).isEqualTo(URI.create(PATH));
        assertThat(body.getProperties())
                .containsEntry(PROBLEM_CODE, CommonErrorCode.CONFLICT.code())
                .doesNotContainKey(PROBLEM_TRACE_ID);
    }

    /**
     * Verifies {@code complete} adds the {@code code} for the status when the problem has none, as for Spring's own
     * exceptions.
     */
    @Test
    void completeAddsCodeWhenMissing() {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.METHOD_NOT_ALLOWED);

        Problems.complete(problem, PATH);

        assertThat(problem.getProperties()).containsEntry(PROBLEM_CODE, CommonErrorCode.METHOD_NOT_ALLOWED.code());
    }

    /**
     * Verifies {@code complete} adds the {@code code} for the status when the problem already has other properties
     * but no {@code code}.
     */
    @Test
    void completeAddsCodeWhenOtherPropertiesExist() {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        problem.setProperty(PROBLEM_ERRORS, List.of());

        Problems.complete(problem, PATH);

        assertThat(problem.getProperties())
                .containsEntry(PROBLEM_CODE, CommonErrorCode.CONFLICT.code())
                .containsKey(PROBLEM_ERRORS);
    }

    /**
     * Verifies {@code complete} adds the current {@code traceId} when tracing has put one in the logging context.
     */
    @Test
    void completeAddsTraceIdFromMdc() {
        MDC.put(MDC_TRACE_ID, TRACE_ID);
        ProblemDetail problem = Problems.of(CommonErrorCode.CONFLICT, DETAIL);

        Problems.complete(problem, PATH);

        assertThat(problem.getProperties()).containsEntry(PROBLEM_TRACE_ID, TRACE_ID);
    }
}
