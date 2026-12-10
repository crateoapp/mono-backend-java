package com.crateo.platform.core.web;

import static com.crateo.platform.core.web.ProblemConstants.DETAIL_INTERNAL_ERROR;
import static com.crateo.platform.core.web.ProblemConstants.DETAIL_REQUEST_FAILED;
import static com.crateo.platform.core.web.ProblemConstants.NO_EXCEPTION;
import static com.crateo.platform.core.web.ProblemConstants.PROBLEM_CODE;
import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.crateo.platform.contracts.error.CommonErrorCode;
import jakarta.servlet.RequestDispatcher;
import java.net.URI;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * Unit tests for {@code ProblemErrorController}: the status taken from the error dispatch and its fallbacks, the
 * generic detail per status class, the original path as {@code instance}, and how the failure is logged.
 */
class ProblemErrorControllerTest {

    private static final String ERROR_PATH = "/error";
    private static final String FAILED_PATH = "/api/v1/auth/public/sign-in";
    private static final String STATUS_AS_TEXT = "404";
    private static final String NOT_AN_EXCEPTION = "not an exception";

    private final ProblemErrorController problemErrorController = new ProblemErrorController();
    private final Logger logger = (Logger) LoggerFactory.getLogger(ProblemErrorController.class);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    private @Nullable Level previousLevel;

    /**
     * Captures the controller's log at {@code DEBUG}, so both log branches of {@code Problems.logFailure} run.
     */
    @BeforeEach
    void captureLog() {
        previousLevel = logger.getLevel();
        logger.setLevel(Level.DEBUG);
        appender.start();
        logger.addAppender(appender);
    }

    /**
     * Restores the logger, so no other test sees the capture or the changed level.
     */
    @AfterEach
    void restoreLog() {
        logger.detachAppender(appender);
        logger.setLevel(previousLevel);
    }

    /**
     * Verifies a client-error status is kept, with the generic detail, its {@code code} and the failed path.
     */
    @Test
    void clientErrorKeepsStatusAndPath() {
        MockHttpServletRequest request = errorDispatch(HttpStatus.NOT_FOUND.value(), null);

        ProblemDetail problem = body(problemErrorController.error(request));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(problem.getDetail()).isEqualTo(DETAIL_REQUEST_FAILED);
        assertThat(problem.getInstance()).isEqualTo(URI.create(FAILED_PATH));
        assertThat(problem.getProperties()).containsEntry(PROBLEM_CODE, CommonErrorCode.NOT_FOUND.code());
    }

    /**
     * Verifies a server-error status gets the internal-error detail, never the container's message.
     */
    @Test
    void serverErrorUsesInternalDetail() {
        MockHttpServletRequest request = errorDispatch(HttpStatus.SERVICE_UNAVAILABLE.value(), null);

        ProblemDetail problem = body(problemErrorController.error(request));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
        assertThat(problem.getDetail()).isEqualTo(DETAIL_INTERNAL_ERROR);
    }

    /**
     * Verifies a missing status is answered with a {@code 500}.
     */
    @Test
    void missingStatusIsInternalError() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI(ERROR_PATH);

        ProblemDetail problem = body(problemErrorController.error(request));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
        assertThat(problem.getDetail()).isEqualTo(DETAIL_INTERNAL_ERROR);
    }

    /**
     * Verifies a status outside {@code 400}..{@code 599} is answered with a {@code 500}.
     *
     * @param status a status that is not an error status
     */
    @ParameterizedTest
    @ValueSource(ints = {200, 399, 600})
    void nonErrorStatusIsInternalError(int status) {
        MockHttpServletRequest request = errorDispatch(status, null);

        ProblemDetail problem = body(problemErrorController.error(request));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
    }

    /**
     * Verifies a status attribute of the wrong type is ignored and answered with a {@code 500}.
     */
    @Test
    void statusOfWrongTypeIsInternalError() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, STATUS_AS_TEXT);

        ProblemDetail problem = body(problemErrorController.error(request));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
    }

    /**
     * Verifies the dispatch's own path is the {@code instance} when the container recorded no original path.
     */
    @Test
    void missingOriginalPathFallsBackToRequestUri() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI(ERROR_PATH);
        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, HttpStatus.BAD_REQUEST.value());

        ProblemDetail problem = body(problemErrorController.error(request));

        assertThat(problem.getInstance()).isEqualTo(URI.create(ERROR_PATH));
    }

    /**
     * Verifies a server error is logged at {@code ERROR} with the recorded exception attached.
     */
    @Test
    void serverErrorIsLoggedWithException() {
        IllegalStateException failure = new IllegalStateException();
        MockHttpServletRequest request = errorDispatch(HttpStatus.INTERNAL_SERVER_ERROR.value(), failure);

        problemErrorController.error(request);

        ILoggingEvent event = onlyEvent();
        assertThat(event.getLevel()).isEqualTo(Level.ERROR);
        assertThat(event.getFormattedMessage()).contains(CommonErrorCode.INTERNAL_ERROR.code());
        assertThat(event.getThrowableProxy().getClassName()).isEqualTo(IllegalStateException.class.getName());
    }

    /**
     * Verifies a client error is logged at {@code DEBUG} with the exception's type name.
     */
    @Test
    void clientErrorIsLoggedWithExceptionType() {
        MockHttpServletRequest request = errorDispatch(HttpStatus.BAD_REQUEST.value(), new IllegalArgumentException());

        problemErrorController.error(request);

        ILoggingEvent event = onlyEvent();
        assertThat(event.getLevel()).isEqualTo(Level.DEBUG);
        assertThat(event.getFormattedMessage())
                .contains(CommonErrorCode.VALIDATION_FAILED.code())
                .contains(IllegalArgumentException.class.getSimpleName());
    }

    /**
     * Verifies a client error without an exception, as from {@code sendError}, is logged with {@code NO_EXCEPTION};
     * an exception attribute of the wrong type counts as none.
     */
    @Test
    void clientErrorWithoutExceptionIsLoggedAsNone() {
        MockHttpServletRequest request = errorDispatch(HttpStatus.NOT_FOUND.value(), null);
        request.setAttribute(RequestDispatcher.ERROR_EXCEPTION, NOT_AN_EXCEPTION);

        problemErrorController.error(request);

        assertThat(onlyEvent().getFormattedMessage()).contains(NO_EXCEPTION);
    }

    /**
     * Returns an error dispatch for a request to {@code FAILED_PATH} that ended with {@code status}.
     *
     * @param status  the status the container recorded
     * @param failure the exception the container recorded, if any
     * @return the request
     */
    private static MockHttpServletRequest errorDispatch(int status, @Nullable Throwable failure) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI(ERROR_PATH);
        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, status);
        request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, FAILED_PATH);
        if (Objects.nonNull(failure)) {
            request.setAttribute(RequestDispatcher.ERROR_EXCEPTION, failure);
        }
        return request;
    }

    /**
     * Returns the problem in {@code response}, asserting it has one and the status matches.
     *
     * @param response the controller's response
     * @return the problem
     */
    private static ProblemDetail body(ResponseEntity<ProblemDetail> response) {
        ProblemDetail problem = response.getBody();
        assertThat(problem).isNotNull();
        assertThat(response.getStatusCode().value()).isEqualTo(problem.getStatus());
        return problem;
    }

    /**
     * Returns the one event the controller logged.
     *
     * @return the event
     */
    private ILoggingEvent onlyEvent() {
        assertThat(appender.list).hasSize(1);
        return appender.list.getFirst();
    }
}
