package com.crateo.platform.security.web;

import static com.crateo.platform.security.SecurityConstants.BEARER_CHALLENGE;
import static com.crateo.platform.security.SecurityConstants.FIELD_EXCEPTION_RESOLVER;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;

/**
 * Answers a request the security filter chain refuses (no token, a bad or revoked token, a forbidden path) the same
 * way as one refused inside a controller: it hands the exception to Spring MVC's exception resolver, which reaches
 * {@code SecurityProblemDetailsHandler}, so every {@code 401} and {@code 403} has one {@code ProblemDetail} format and
 * one log line. A {@code 401} also carries {@code WWW-Authenticate: Bearer}, without saying what was wrong with the
 * token.
 *
 * <p>A class, not a record: it is a service, and a record would expose its {@code HandlerExceptionResolver} through an
 * accessor and give it meaningless {@code equals} and {@code toString}.
 */
@SuppressWarnings("ClassCanBeRecord")
public class SecurityFailureResponder implements AuthenticationEntryPoint, AccessDeniedHandler {

    private static final Logger log = LoggerFactory.getLogger(SecurityFailureResponder.class);

    private final HandlerExceptionResolver exceptionResolver;

    /**
     * Creates the responder.
     *
     * @param exceptionResolver Spring MVC's composite exception resolver
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code exceptionResolver} is null
     */
    public SecurityFailureResponder(@NotNull HandlerExceptionResolver exceptionResolver) {
        Guards.requireNonNull(exceptionResolver, FIELD_EXCEPTION_RESOLVER);
        this.exceptionResolver = exceptionResolver;
    }

    /**
     * Answers {@code 401 COMMON_UNAUTHENTICATED} with a bearer challenge.
     *
     * @param request       the request
     * @param response      the response
     * @param authException why authentication failed; never sent to the client
     * @throws IOException when the response can't be written
     */
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, BEARER_CHALLENGE);
        respond(request, response, authException, HttpStatus.UNAUTHORIZED);
    }

    /**
     * Answers {@code 403 COMMON_FORBIDDEN}.
     *
     * @param request               the request
     * @param response              the response
     * @param accessDeniedException why access was denied; never sent to the client
     * @throws IOException when the response can't be written
     */
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        respond(request, response, accessDeniedException, HttpStatus.FORBIDDEN);
    }

    /**
     * Lets the exception resolver write the problem response; if no handler took the exception, logs a warning (the
     * client gets no {@code ProblemDetail}, so {@code SecurityProblemDetailsHandler} is missing or broken) and sends a
     * bare {@code fallbackStatus} so the request is never answered with an empty {@code 200}.
     *
     * @param request        the request
     * @param response       the response
     * @param exception      the security exception
     * @param fallbackStatus the status to send when no handler took it
     * @throws IOException when the response can't be written
     */
    private void respond(HttpServletRequest request, HttpServletResponse response, RuntimeException exception,
                         HttpStatus fallbackStatus) throws IOException {
        ModelAndView resolved = exceptionResolver.resolveException(request, response, null, exception);
        if (Objects.isNull(resolved)) {
            log.atWarn().setMessage("No handler resolved {} for {} {}; sent a plain {}")
                    .addArgument(() -> exception.getClass().getSimpleName()).addArgument(request::getMethod)
                    .addArgument(request::getRequestURI).addArgument(fallbackStatus::value)
                    .log();
            response.sendError(fallbackStatus.value());
        }
    }
}
