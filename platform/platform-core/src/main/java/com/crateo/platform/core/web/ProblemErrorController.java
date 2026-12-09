package com.crateo.platform.core.web;

import static com.crateo.platform.core.web.ProblemConstants.DETAIL_INTERNAL_ERROR;
import static com.crateo.platform.core.web.ProblemConstants.DETAIL_REQUEST_FAILED;
import static com.crateo.platform.core.web.ProblemConstants.MAX_ERROR_STATUS;
import static com.crateo.platform.core.web.ProblemConstants.MIN_ERROR_STATUS;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotNull;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

/**
 * Answers the servlet container's {@code /error} dispatch with the same RFC 9457 {@code ProblemDetail} every other
 * failure uses, in place of Boot's {@code BasicErrorController} body. It only sees failures that never reached
 * {@code ProblemDetailsHandler}: an exception thrown by a servlet filter, or a {@code sendError} call. Being an
 * {@code ErrorController} bean, it switches Boot's default off. The security chain permits only the
 * {@code ERROR} dispatch here, so a client calling {@code /error} directly is still refused.
 */
@RestController
public class ProblemErrorController implements ErrorController {

    private static final Logger log = LoggerFactory.getLogger(ProblemErrorController.class);

    /**
     * Builds the problem for the failed request: the status the container recorded (a {@code 500} when it is
     * missing or not an error status), a generic {@code detail} that never echoes the failure, and the original
     * request path as {@code instance}. The failure is logged like those {@code ProblemDetailsHandler} handles.
     * Every {@code RequestMethod} is listed because the error dispatch keeps the failed request's method: a failed
     * {@code POST} arrives as {@code POST /error}, and a narrower mapping would answer it with a {@code 405}.
     *
     * @param request the error dispatch, carrying the container's {@code jakarta.servlet.error.*} attributes
     * @return the problem response with the recorded status
     */
    @RequestMapping(value = "/error", method = {RequestMethod.GET, RequestMethod.HEAD, RequestMethod.POST,
            RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE, RequestMethod.OPTIONS, RequestMethod.TRACE})
    public ResponseEntity<ProblemDetail> error(@NotNull HttpServletRequest request) {
        HttpStatusCode status = errorStatus(request);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detailFor(status));
        ResponseEntity<ProblemDetail> response = Problems.respond(problem, originalPath(request));
        Problems.logFailure(log, problem, failure(request).orElse(null));
        return response;
    }

    /**
     * Returns the status the container recorded for the failure, or {@code INTERNAL_SERVER_ERROR} when it recorded
     * none or one outside {@code MIN_ERROR_STATUS}..{@code MAX_ERROR_STATUS}.
     *
     * @param request the error dispatch
     * @return the status to answer with
     */
    private static HttpStatusCode errorStatus(HttpServletRequest request) {
        return attribute(request, RequestDispatcher.ERROR_STATUS_CODE, Integer.class)
                .filter(code -> code >= MIN_ERROR_STATUS && code <= MAX_ERROR_STATUS)
                .map(HttpStatusCode::valueOf)
                .orElse(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /**
     * Returns the client-visible detail for {@code status}: {@code DETAIL_INTERNAL_ERROR} for a server error,
     * {@code DETAIL_REQUEST_FAILED} otherwise. The container's own message is never used, as it may hold internals.
     *
     * @param status the status being answered
     * @return the detail
     */
    private static String detailFor(HttpStatusCode status) {
        return status.is5xxServerError() ? DETAIL_INTERNAL_ERROR : DETAIL_REQUEST_FAILED;
    }

    /**
     * Returns the path of the request that failed, falling back to the dispatch's own path when the container
     * recorded none.
     *
     * @param request the error dispatch
     * @return the path, e.g. {@code /api/v1/auth/public/sign-in}
     */
    private static String originalPath(HttpServletRequest request) {
        return attribute(request, RequestDispatcher.ERROR_REQUEST_URI, String.class)
                .orElseGet(request::getRequestURI);
    }

    /**
     * Returns the exception the container recorded for the failure, if any; a {@code sendError} call records none.
     *
     * @param request the error dispatch
     * @return the exception, or empty
     */
    private static Optional<Throwable> failure(HttpServletRequest request) {
        return attribute(request, RequestDispatcher.ERROR_EXCEPTION, Throwable.class);
    }

    /**
     * Returns the request attribute {@code name} when it is present and of {@code type}.
     *
     * @param request the error dispatch
     * @param name    the attribute name
     * @param type    the expected type
     * @param <T>     the attribute type
     * @return the attribute, or empty when it is missing or of another type
     */
    private static <T> Optional<T> attribute(HttpServletRequest request, String name, Class<T> type) {
        return Optional.ofNullable(request.getAttribute(name))
                .filter(type::isInstance)
                .map(type::cast);
    }
}
