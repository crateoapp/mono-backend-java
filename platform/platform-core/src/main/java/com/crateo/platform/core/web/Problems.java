package com.crateo.platform.core.web;

import static com.crateo.platform.core.CoreConstants.MDC_TRACE_ID;
import static com.crateo.platform.core.web.ProblemConstants.NO_EXCEPTION;
import static com.crateo.platform.core.web.ProblemConstants.PROBLEM_CODE;
import static com.crateo.platform.core.web.ProblemConstants.PROBLEM_TRACE_ID;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.ErrorCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.MDC;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

/**
 * Builds the RFC 9457 {@code ProblemDetail} responses used everywhere, so every error carries the same fields:
 * {@code status}, {@code title}, {@code detail}, {@code instance} (the request path), a stable {@code code} and, when
 * tracing is active, the {@code traceId}. Static and framework-light so both {@code ProblemDetailsHandler} and the
 * security module's handler use it; constraints on its parameters are documentation only (static methods are never
 * validated), so callers pass non-null values as the package's {@code @NullMarked} contract requires.
 */
public final class Problems {

    /**
     * The common code reported for an HTTP status that has no more specific code, e.g. Spring's own 405. Only
     * statuses with exactly one common code are listed; {@code CONFLICT} stands for 409.
     */
    private static final Map<Integer, CommonErrorCode> CODE_BY_STATUS = Stream.of(
                    CommonErrorCode.VALIDATION_FAILED,
                    CommonErrorCode.UNAUTHENTICATED,
                    CommonErrorCode.FORBIDDEN,
                    CommonErrorCode.NOT_FOUND,
                    CommonErrorCode.METHOD_NOT_ALLOWED,
                    CommonErrorCode.NOT_ACCEPTABLE,
                    CommonErrorCode.CONFLICT,
                    CommonErrorCode.UNSUPPORTED_MEDIA_TYPE,
                    CommonErrorCode.RATE_LIMITED,
                    CommonErrorCode.INTERNAL_ERROR,
                    CommonErrorCode.MODULE_UNAVAILABLE)
            .collect(Collectors.toUnmodifiableMap(CommonErrorCode::httpStatus, Function.identity()));

    /**
     * Not instantiable.
     */
    private Problems() {
    }

    /**
     * Creates the problem for {@code errorCode}: its HTTP status, its {@code code} and {@code detail}.
     *
     * @param errorCode the stable error code
     * @param detail    the client-visible detail; must never contain secrets or personal data
     * @return the problem, without the request-specific fields (see {@code respond})
     */
    public static ProblemDetail of(@NotNull ErrorCode errorCode, @NotBlank String detail) {
        HttpStatusCode status = HttpStatusCode.valueOf(errorCode.httpStatus());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty(PROBLEM_CODE, errorCode.code());
        return problem;
    }

    /**
     * Returns the common code for {@code status}: the one listed for it, else {@code COMMON_INTERNAL_ERROR} for a
     * 5xx and {@code COMMON_VALIDATION_FAILED} for any other status.
     *
     * @param status the HTTP status
     * @return the common error code
     */
    public static ErrorCode codeFor(@NotNull HttpStatusCode status) {
        CommonErrorCode listed = CODE_BY_STATUS.get(status.value());
        if (Objects.nonNull(listed)) {
            return listed;
        }
        return status.is5xxServerError() ? CommonErrorCode.INTERNAL_ERROR : CommonErrorCode.VALIDATION_FAILED;
    }

    /**
     * Completes {@code problem} for the current request and wraps it in a response: sets {@code instance} to
     * {@code requestPath}, adds a {@code code} from its status when it has none yet, and adds the current
     * {@code traceId} when tracing has put one in the logging context.
     *
     * @param problem     the problem to complete
     * @param requestPath the request URI path, e.g. {@code /api/v1/inventory/products}
     * @return the response with the problem as its body and the problem's status
     */
    public static ResponseEntity<ProblemDetail> respond(@NotNull ProblemDetail problem, @NotNull String requestPath) {
        complete(problem, requestPath);
        return ResponseEntity.status(problem.getStatus()).body(problem);
    }

    /**
     * Fills in the request-specific fields of {@code problem}, in place: {@code instance}, a {@code code} when it has
     * none, and the {@code traceId} when present.
     *
     * @param problem     the problem to complete
     * @param requestPath the request URI path
     */
    static void complete(ProblemDetail problem, String requestPath) {
        problem.setInstance(URI.create(requestPath));
        if (!hasCode(problem)) {
            problem.setProperty(PROBLEM_CODE, codeFor(HttpStatusCode.valueOf(problem.getStatus())).code());
        }
        String traceId = MDC.get(MDC_TRACE_ID);
        if (StringUtils.isNotBlank(traceId)) {
            problem.setProperty(PROBLEM_TRACE_ID, traceId);
        }
    }

    /**
     * Logs a handled failure on {@code log}: server errors at {@code ERROR} with the stack trace, client errors at
     * {@code DEBUG} with only the exception type, so request content never reaches the logs. A failure without an
     * {@code exception} logs {@code NO_EXCEPTION} as its type.
     *
     * @param log       the caller's logger, so the entry keeps the caller's category
     * @param problem   the completed problem being returned
     * @param exception the exception it reports, if any
     */
    static void logFailure(Logger log, ProblemDetail problem, @Nullable Throwable exception) {
        Object code = Objects.requireNonNull(problem.getProperties()).get(PROBLEM_CODE);
        if (HttpStatusCode.valueOf(problem.getStatus()).is5xxServerError()) {
            log.error("Request failed with {}", code, exception);
        } else {
            log.atDebug()
                    .setMessage("Request rejected with {} ({})")
                    .addArgument(code)
                    .addArgument(() -> typeName(exception))
                    .log();
        }
    }

    /**
     * Returns the simple class name of {@code exception}, or {@code NO_EXCEPTION} when there is none.
     *
     * @param exception the exception, if any
     * @return the type name to log
     */
    private static String typeName(@Nullable Throwable exception) {
        return Objects.isNull(exception) ? NO_EXCEPTION : exception.getClass().getSimpleName();
    }

    /**
     * Returns whether {@code problem} already carries a {@code code} property.
     *
     * @param problem the problem
     * @return {@code true} when {@code code} is set
     */
    private static boolean hasCode(ProblemDetail problem) {
        Map<String, Object> properties = problem.getProperties();
        return Objects.nonNull(properties) && properties.containsKey(PROBLEM_CODE);
    }
}
