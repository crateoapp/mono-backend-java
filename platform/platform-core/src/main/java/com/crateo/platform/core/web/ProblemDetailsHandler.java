package com.crateo.platform.core.web;

import static com.crateo.platform.core.web.ProblemConstants.DETAIL_INTERNAL_ERROR;
import static com.crateo.platform.core.web.ProblemConstants.DETAIL_INVALID_REQUEST;
import static com.crateo.platform.core.web.ProblemConstants.DETAIL_UNREADABLE_BODY;
import static com.crateo.platform.core.web.ProblemConstants.ENUM_NAME_SEPARATOR;
import static com.crateo.platform.core.web.ProblemConstants.FIELD_SEPARATOR;
import static com.crateo.platform.core.web.ProblemConstants.FIELD_UNNAMED;
import static com.crateo.platform.core.web.ProblemConstants.INDEX_FORMAT;
import static com.crateo.platform.core.web.ProblemConstants.MSG_INVALID_VALUE;
import static com.crateo.platform.core.web.ProblemConstants.MSG_ONE_OF;
import static com.crateo.platform.core.web.ProblemConstants.PROBLEM_ERRORS;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import jakarta.validation.constraints.NotNull;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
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
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.InvalidFormatException;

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
        Problems.logFailure(log, problem, exception);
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
        Problems.logFailure(log, problem, exception);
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
        Problems.logFailure(log, problem, exception);
        return Problems.respond(problem, request.getRequestURI());
    }

    /**
     * Reports an invalid {@code @Valid} request body or {@code @ModelAttribute} query object as
     * {@code COMMON_VALIDATION_FAILED}, listing each invalid field.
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
     * Reports an unreadable request body. A contract type's guard rejection is reported as is, and an unknown enum
     * value as a field error listing the allowed values; otherwise a fixed detail is sent, never the parser's message.
     */
    @Override
    protected @Nullable ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException exception, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        ProblemDetail problem = rejectedByGuard(exception)
                .map(rejected -> Problems.of(rejected.errorCode(), rejected.getMessage()))
                .or(() -> unknownEnumValue(exception).map(violation -> validationProblem(List.of(violation))))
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
        Problems.logFailure(log, problem, exception);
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
     * Returns the violation for a body value that names no constant of its enum, naming the field and the allowed
     * values but never the rejected value.
     *
     * @param exception the unreadable-body exception
     * @return the violation, or empty when the body failed for another reason
     */
    private static Optional<FieldViolation> unknownEnumValue(HttpMessageNotReadableException exception) {
        return ExceptionUtils.getThrowableList(exception).stream()
                .filter(InvalidFormatException.class::isInstance)
                .map(InvalidFormatException.class::cast)
                .filter(invalid -> Objects.nonNull(invalid.getTargetType()) && invalid.getTargetType().isEnum())
                .findFirst()
                .map(invalid -> new FieldViolation(fieldPath(invalid.getPath()),
                        String.format(MSG_ONE_OF, enumNames(invalid.getTargetType()))));
    }

    /**
     * Joins {@code path} into a field path such as {@code roles[0].role}, like Spring's field errors.
     *
     * @param path the parser's path to the value
     * @return the field path, or {@code FIELD_UNNAMED} when the value is the whole body
     */
    private static String fieldPath(List<JacksonException.Reference> path) {
        StringBuilder field = new StringBuilder();
        for (JacksonException.Reference reference : path) {
            if (Objects.nonNull(reference.getPropertyName())) {
                field.append(field.isEmpty() ? StringUtils.EMPTY : FIELD_SEPARATOR).append(reference.getPropertyName());
            } else {
                field.append(String.format(INDEX_FORMAT, reference.getIndex()));
            }
        }
        return field.isEmpty() ? FIELD_UNNAMED : field.toString();
    }

    /**
     * Lists the constant names of {@code enumType}, comma-separated.
     *
     * @param enumType the enum
     * @return the names, e.g. {@code ACTIVE, DEACTIVATED}
     */
    private static String enumNames(Class<?> enumType) {
        return Arrays.stream(enumType.getEnumConstants())
                .map(constant -> ((Enum<?>) constant).name())
                .collect(Collectors.joining(ENUM_NAME_SEPARATOR));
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
     * Converts a binding error to a violation: a {@code FieldError} keeps its field path, any other error (e.g. a
     * class-level constraint) is reported against its object name. A value that could not be converted, such as a
     * query parameter naming no enum constant, gets a fixed message instead of the converter's, which quotes the value.
     *
     * @param error the binding error
     * @return the violation
     */
    private static FieldViolation toViolation(ObjectError error) {
        if (error instanceof FieldError fieldError && fieldError.isBindingFailure()) {
            return new FieldViolation(fieldError.getField(), conversionMessage(fieldError));
        }
        String field = error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName();
        return new FieldViolation(field, messageOf(error));
    }

    /**
     * Returns the message for a value that could not be converted to its field's type: the allowed values for an
     * enum, {@code MSG_INVALID_VALUE} otherwise.
     *
     * @param error the binding failure
     * @return the message
     */
    private static String conversionMessage(FieldError error) {
        Class<?> requiredType = error.contains(TypeMismatchException.class)
                ? error.unwrap(TypeMismatchException.class).getRequiredType()
                : null;
        return Objects.nonNull(requiredType) && requiredType.isEnum()
                ? String.format(MSG_ONE_OF, enumNames(requiredType))
                : MSG_INVALID_VALUE;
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
     * @return the path, e.g. {@code /inventory/api/v1/products}
     */
    private static String requestPath(WebRequest request) {
        return ((ServletWebRequest) request).getRequest().getRequestURI();
    }
}
