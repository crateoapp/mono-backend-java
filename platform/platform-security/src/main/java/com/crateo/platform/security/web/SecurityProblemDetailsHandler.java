package com.crateo.platform.security.web;

import static com.crateo.platform.security.SecurityConstants.DETAIL_FORBIDDEN;
import static com.crateo.platform.security.SecurityConstants.DETAIL_UNAUTHENTICATED;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.ErrorCode;
import com.crateo.platform.core.web.Problems;
import com.crateo.platform.security.authentication.CrateoAuthentication;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Reports security exceptions thrown inside a controller call, such as {@code AccessDeniedException} from a failed
 * {@code @PreAuthorize}, as {@code 403 COMMON_FORBIDDEN} or {@code 401 COMMON_UNAUTHENTICATED}. Spring tries
 * {@code @RestControllerAdvice} beans in priority order and uses the first that has a matching handler, so this runs
 * first; otherwise {@code ProblemDetailsHandler}'s catch-all would turn these into {@code 500}s. Failures raised by
 * the security filter chain itself, before a controller runs, are handed here too by {@code SecurityFailureResponder},
 * so both produce the same response. Every denied attempt is logged (PRD §5), with IDs only.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SecurityProblemDetailsHandler {

    private static final Logger log = LoggerFactory.getLogger(SecurityProblemDetailsHandler.class);

    /**
     * Logs the denied attempt, then reports it (including Spring Security's {@code AuthorizationDeniedException}) as
     * {@code COMMON_FORBIDDEN}, without saying which permission was missing.
     *
     * @param exception the exception
     * @param request   the current request
     * @return the problem response
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(
            @NotNull AccessDeniedException exception, @NotNull HttpServletRequest request) {
        logDenied(request);
        return respond(CommonErrorCode.FORBIDDEN, DETAIL_FORBIDDEN, exception, request);
    }

    /**
     * Reports a missing or invalid authentication as {@code COMMON_UNAUTHENTICATED}, without saying why it failed.
     *
     * @param exception the exception
     * @param request   the current request
     * @return the problem response
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleAuthentication(
            @NotNull AuthenticationException exception, @NotNull HttpServletRequest request) {
        return respond(CommonErrorCode.UNAUTHENTICATED, DETAIL_UNAUTHENTICATED, exception, request);
    }

    /**
     * Logs the failure at {@code DEBUG} (type only) and builds the problem response for {@code errorCode}.
     *
     * @param errorCode the error code to report
     * @param detail    the fixed client-visible detail
     * @param exception the exception being reported
     * @param request   the current request
     * @return the problem response
     */
    private static ResponseEntity<ProblemDetail> respond(
            ErrorCode errorCode, String detail, RuntimeException exception, HttpServletRequest request) {
        log.atDebug()
            .setMessage("Request rejected with {} ({})")
            .addArgument(errorCode::code)
            .addArgument(() -> exception.getClass().getSimpleName())
            .log();
        return Problems.respond(Problems.of(errorCode, detail), request.getRequestURI());
    }

    /**
     * Logs a denied attempt at {@code INFO}: the method and path, and the user and business when a token
     * authenticated the request. Never the missing permission or any personal data.
     *
     * @param request the denied request
     */
    private static void logDenied(HttpServletRequest request) {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof CrateoAuthentication authentication) {
            CrateoPrincipal principal = authentication.crateoPrincipal();
            log.info("Denied {} {} to user {} of business {}", request.getMethod(), request.getRequestURI(),
                    principal.userId(), principal.tenant().value());
            return;
        }
        log.info("Denied {} {} to an unauthenticated caller", request.getMethod(), request.getRequestURI());
    }
}
