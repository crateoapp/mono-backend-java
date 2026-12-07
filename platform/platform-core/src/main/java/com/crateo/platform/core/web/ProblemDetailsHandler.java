package com.crateo.platform.core.web;

import static com.crateo.platform.core.CoreConstants.DETAIL_INTERNAL_ERROR;
import static com.crateo.platform.core.CoreConstants.DETAIL_INVALID_REQUEST;
import static com.crateo.platform.core.CoreConstants.DETAIL_UNREADABLE_BODY;
import static com.crateo.platform.core.CoreConstants.FIELD_UNNAMED;
import static com.crateo.platform.core.CoreConstants.MSG_INVALID_VALUE;
import static com.crateo.platform.core.CoreConstants.PROBLEM_CODE;
import static com.crateo.platform.core.CoreConstants.PROBLEM_ERRORS;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every exception that leaves a controller into an RFC 9457 {@code ProblemDetail} with a stable {@code code}
 * (see {@code Problems}). Spring MVC's own exceptions (404, 405, 415, missing parameters, ...) are handled by the
 * {@code ResponseEntityExceptionHandler} base and completed here. Runs last, so a more specific handler, such as the
 * security module's for {@code AccessDeniedException}, always wins. Never sends internal messages or rejected values
 * to clients; server errors are logged with their stack trace, client errors only at {@code DEBUG}.
 */
@Order
@RestControllerAdvice
public class ProblemDetailsHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ProblemDetailsHandler.class);

    /**
     * Reports a {@code CrateoException} (including {@code ModuleCallException}) with its own error code, status and
     * client-safe detail.
     *
     * @param exception the exception
     * @param request   the current request
     * @return the problem response
     */
    @ExceptionHandler(CrateoException.class)
    public ResponseEntity<ProblemDetail> handleCrateoException(
            @NotNull CrateoException exception, @NotNull HttpServletRequest request) {
        ProblemDetail problem = Problems.of(exception.errorCode(), exception.getMessage());
        logFailure(problem, exception);
        return Problems.respond(problem, request.getRequestURI());
    }

    /**
     * Reports a {@code ConstraintViolationException} from method validation on a {@code @Validated} bean as
     * {@code COMMON_VALIDATION_FAILED}, listing each violated property and its message.
     *
     * @param exception the exception
     * @param request   the current request
     * @return the problem response
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(
            @NotNull ConstraintViolationException exception, @NotNull HttpServletRequest request) {
        List<FieldViolation> violations = exception.getConstraintViolations().stream()
                .map(ProblemDetailsHandler::toViolation)
                .toList();
        ProblemDetail problem = validationProblem(violations);
        logFailure(problem, exception);
        return Problems.respond(problem, request.getRequestURI());
    }

    /**
     * Reports any exception no other handler claimed as {@code COMMON_INTERNAL_ERROR} with a fixed detail, logging
     * the exception with its stack trace.
     *
     * @param exception the exception
     * @param request   the current request
     * @return the problem response
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(
            @NotNull Exception exception, @NotNull HttpServletRequest request) {
        ProblemDetail problem = Problems.of(CommonErrorCode.INTERNAL_ERROR, DETAIL_INTERNAL_ERROR);
        logFailure(problem, exception);
        return Problems.respond(problem, request.getRequestURI());
    }

    /**
     * Reports an invalid {@code @Valid} request body as {@code COMMON_VALIDATION_FAILED}, listing each invalid field.
     */
    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        List<FieldViolation> violations = exception.getBindingResult().getAllErrors().stream()
                .map(ProblemDetailsHandler::toViolation)
                .toList();
        return handleExceptionInternal(exception, validationProblem(violations), headers, status, request);
    }

    /**
     * Reports a failed constraint on a controller method's parameters (path variables, query parameters, request
     * bodies) as {@code COMMON_VALIDATION_FAILED}, listing each invalid parameter or field.
     */
    @Override
    protected @Nullable ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException exception, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        List<FieldViolation> violations = exception.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> toViolation(result, error)))
                .toList();
        return handleExceptionInternal(exception, validationProblem(violations), headers, status, request);
    }

    /**
     * Reports an unreadable request body. When a contract type's guard rejected a value while the JSON was being
     * read, its {@code CrateoException} is reported as is; otherwise a fixed detail is sent, never the parser's
     * message.
     */
    @Override
    protected @Nullable ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException exception, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        ProblemDetail problem = rejectedByGuard(exception)
                .map(rejected -> Problems.of(rejected.errorCode(), rejected.getMessage()))
                .orElseGet(() -> Problems.of(CommonErrorCode.VALIDATION_FAILED, DETAIL_UNREADABLE_BODY));
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    /**
     * Completes every response this handler and its base build: adds {@code instance}, a {@code code} when the body
     * has none and the {@code traceId}, then logs the failure.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception exception, @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode,
            WebRequest request) {
        ProblemDetail problem = body instanceof ProblemDetail detail
                ? detail
                : ProblemDetail.forStatus(statusCode);
        Problems.complete(problem, requestPath(request));
        logFailure(problem, exception);
        return ResponseEntity.status(statusCode).headers(headers).body(problem);
    }

    /**
     * Returns the {@code CrateoException} a contract type's guard threw while the body was being read, if any. Searches
     * the whole cause chain ({@code ExceptionUtils.getThrowableList} is safe against circular chains). Returns an
     * {@code Optional} rather than a nullable value because commons-lang3 is unannotated and the IDE misjudges its
     * nullness; plain malformed JSON gives an empty result.
     *
     * @param exception the unreadable-body exception
     * @return the guard's exception, or empty when the body was simply malformed
     */
    private static Optional<CrateoException> rejectedByGuard(HttpMessageNotReadableException exception) {
        return ExceptionUtils.getThrowableList(exception).stream()
                .filter(CrateoException.class::isInstance)
                .map(CrateoException.class::cast)
                .findFirst();
    }

    /**
     * Creates the {@code COMMON_VALIDATION_FAILED} problem with {@code violations} as its {@code errors}.
     *
     * @param violations the invalid inputs
     * @return the problem
     */
    private static ProblemDetail validationProblem(List<FieldViolation> violations) {
        ProblemDetail problem = Problems.of(CommonErrorCode.VALIDATION_FAILED, DETAIL_INVALID_REQUEST);
        problem.setProperty(PROBLEM_ERRORS, violations);
        return problem;
    }

    /**
     * Converts a binding error to a violation: a field error keeps its field path, any other error is reported
     * against its object name.
     *
     * @param error the binding error
     * @return the violation
     */
    private static FieldViolation toViolation(MessageSourceResolvable error) {
        String field = error instanceof FieldError fieldError ? fieldError.getField() : objectName(error);
        return new FieldViolation(field, messageOf(error));
    }

    /**
     * Converts one error of a method parameter to a violation: a field error inside the parameter keeps its field
     * path; any other error is reported against the parameter name.
     *
     * @param result the parameter's validation result
     * @param error  one of its errors
     * @return the violation
     */
    private static FieldViolation toViolation(ParameterValidationResult result, MessageSourceResolvable error) {
        String field = error instanceof FieldError fieldError
                ? fieldError.getField()
                : Objects.requireNonNullElse(result.getMethodParameter().getParameterName(), FIELD_UNNAMED);
        return new FieldViolation(field, messageOf(error));
    }

    /**
     * Converts a Bean Validation violation to a violation named after the last node of its property path, e.g.
     * {@code module} for {@code dataSource.module}.
     *
     * @param violation the constraint violation
     * @return the violation
     */
    private static FieldViolation toViolation(ConstraintViolation<?> violation) {
        String field = FIELD_UNNAMED;
        for (Path.Node node : violation.getPropertyPath()) {
            String name = node.getName();
            if (StringUtils.isNotBlank(name)) {
                field = name;
            }
        }
        String message = violation.getMessage();
        return new FieldViolation(field, StringUtils.isBlank(message) ? MSG_INVALID_VALUE : message);
    }

    /**
     * Returns the object name of a non-field binding error, or {@code FIELD_UNNAMED} when it has none.
     *
     * @param error the binding error
     * @return the object name
     */
    private static String objectName(MessageSourceResolvable error) {
        return error instanceof ObjectError objectError ? objectError.getObjectName() : FIELD_UNNAMED;
    }

    /**
     * Returns the error's default message, or a fixed text when it has none.
     *
     * @param error the error
     * @return the message
     */
    private static String messageOf(MessageSourceResolvable error) {
        String message = error.getDefaultMessage();
        return StringUtils.isBlank(message) ? MSG_INVALID_VALUE : message;
    }

    /**
     * Returns the request URI path of {@code request}.
     *
     * @param request the current request
     * @return the path, e.g. {@code /api/v1/inventory/products}
     */
    private static String requestPath(WebRequest request) {
        return ((ServletWebRequest) request).getRequest().getRequestURI();
    }

    /**
     * Logs a handled failure: server errors at {@code ERROR} with the stack trace, client errors at {@code DEBUG}
     * with only the exception type, so request content never reaches the logs.
     *
     * @param problem   the problem being returned
     * @param exception the exception it reports
     */
    private static void logFailure(ProblemDetail problem, Exception exception) {
        Object code = Objects.requireNonNull(problem.getProperties()).get(PROBLEM_CODE);
        if (HttpStatusCode.valueOf(problem.getStatus()).is5xxServerError()) {
            log.error("Request failed with {}", code, exception);
        } else {
            log.atDebug()
                    .setMessage("Request rejected with {} ({})")
                    .addArgument(code)
                    .addArgument(() -> exception.getClass().getSimpleName())
                    .log();
        }
    }
}
