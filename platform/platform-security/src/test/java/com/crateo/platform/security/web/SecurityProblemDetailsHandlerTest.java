package com.crateo.platform.security.web;

import static com.crateo.platform.security.SecurityConstants.DETAIL_FORBIDDEN;
import static com.crateo.platform.security.SecurityConstants.DETAIL_UNAUTHENTICATED;
import static com.crateo.platform.security.testsupport.SecurityFixtures.BUSINESS_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.USER_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.authentication;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.crateo.platform.contracts.error.CommonErrorCode;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.crateo.platform.core.web.ProblemDetailsHandler;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tests that security exceptions thrown inside a controller call become {@code 403}/{@code 401} problems, even with
 * {@code ProblemDetailsHandler}'s catch-all registered: the security handler has the higher priority. The core
 * handler is registered first on purpose, so the test proves the ordering comes from {@code @Order}, not from
 * registration order.
 */
class SecurityProblemDetailsHandlerTest {

    private static final String ACCESS_DENIED_PATH = "/test/access-denied";
    private static final String AUTHORIZATION_DENIED_PATH = "/test/authorization-denied";
    private static final String BAD_CREDENTIALS_PATH = "/test/bad-credentials";
    private static final String INTERNAL_REASON = "missing permission STOCK_ADJUST on location 42";

    private static final String JSON_STATUS = "$.status";
    private static final String JSON_CODE = "$.code";
    private static final String JSON_DETAIL = "$.detail";
    private static final String JSON_INSTANCE = "$.instance";

    private static final String METHOD_GET = "GET";

    private static MockMvc mvc;

    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
    private final Logger handlerLogger = (Logger) LoggerFactory.getLogger(SecurityProblemDetailsHandler.class);

    /**
     * Builds Spring MVC with both handlers, the low-priority core handler listed first.
     */
    @BeforeAll
    static void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new TestController())
                .setControllerAdvice(new ProblemDetailsHandler(), new SecurityProblemDetailsHandler())
                .build();
    }

    /**
     * Captures the handler's log lines.
     */
    @BeforeEach
    void captureLogs() {
        logs.start();
        handlerLogger.addAppender(logs);
    }

    /**
     * Stops capturing log lines and clears the security context.
     */
    @AfterEach
    void releaseLogs() {
        handlerLogger.detachAppender(logs);
        SecurityContextHolder.clearContext();
    }

    /**
     * Lists each endpoint with the error code and detail it must produce.
     *
     * @return path, expected code and expected detail
     */
    static Stream<Arguments> securityFailures() {
        return Stream.of(
                Arguments.of(ACCESS_DENIED_PATH, CommonErrorCode.FORBIDDEN, DETAIL_FORBIDDEN),
                Arguments.of(AUTHORIZATION_DENIED_PATH, CommonErrorCode.FORBIDDEN, DETAIL_FORBIDDEN),
                Arguments.of(BAD_CREDENTIALS_PATH, CommonErrorCode.UNAUTHENTICATED, DETAIL_UNAUTHENTICATED));
    }

    /**
     * Verifies each security failure gets its own status and code with a fixed detail, never the internal reason
     * (such as which permission was missing), and never the catch-all's {@code 500}.
     *
     * @param path      the endpoint that throws
     * @param errorCode the expected code and status
     * @param detail    the expected fixed detail
     * @throws Exception when the request fails
     */
    @ParameterizedTest
    @MethodSource("securityFailures")
    void securityFailureIsReportedWithItsOwnCode(String path, CommonErrorCode errorCode, String detail)
            throws Exception {
        mvc.perform(get(path))
                .andExpect(status().is(errorCode.httpStatus()))
                .andExpect(jsonPath(JSON_STATUS).value(errorCode.httpStatus()))
                .andExpect(jsonPath(JSON_CODE).value(errorCode.code()))
                .andExpect(jsonPath(JSON_DETAIL).value(detail))
                .andExpect(jsonPath(JSON_INSTANCE).value(path))
                .andExpect(content().string(not(containsString(INTERNAL_REASON))));
    }

    /**
     * Verifies a denied attempt by a signed-in user is logged at {@code INFO} with the method, path, user and
     * business, and never the internal reason (PRD §5).
     *
     * @throws Exception when the request fails
     */
    @Test
    void deniedAttemptOfUserIsLogged() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(authentication());

        mvc.perform(get(ACCESS_DENIED_PATH));

        assertThat(logs.list).filteredOn(event -> event.getLevel() == Level.INFO).singleElement()
                .satisfies(event -> assertThat(event.getFormattedMessage())
                        .contains(METHOD_GET, ACCESS_DENIED_PATH, USER_ID.toString(), BUSINESS_ID.toString())
                        .doesNotContain(INTERNAL_REASON));
    }

    /**
     * Verifies a denied attempt without a signed-in user is logged at {@code INFO} with the method and path.
     *
     * @throws Exception when the request fails
     */
    @Test
    void deniedAttemptWithoutUserIsLogged() throws Exception {
        mvc.perform(get(ACCESS_DENIED_PATH));

        assertThat(logs.list).filteredOn(event -> event.getLevel() == Level.INFO).singleElement()
                .satisfies(event -> assertThat(event.getFormattedMessage())
                        .contains(METHOD_GET, ACCESS_DENIED_PATH)
                        .doesNotContain(USER_ID.toString(), INTERNAL_REASON));
    }

    /**
     * Test-only endpoints, one per security failure.
     */
    @RestController
    static class TestController {

        /**
         * Throws a plain {@code AccessDeniedException}.
         */
        @GetMapping(ACCESS_DENIED_PATH)
        void accessDenied() {
            throw new AccessDeniedException(INTERNAL_REASON);
        }

        /**
         * Throws the {@code AuthorizationDeniedException} a failed {@code @PreAuthorize} raises.
         */
        @GetMapping(AUTHORIZATION_DENIED_PATH)
        void authorizationDenied() {
            throw new AuthorizationDeniedException(INTERNAL_REASON, new AuthorizationDecision(false));
        }

        /**
         * Throws an {@code AuthenticationException}.
         */
        @GetMapping(BAD_CREDENTIALS_PATH)
        void badCredentials() {
            throw new BadCredentialsException(INTERNAL_REASON);
        }
    }
}
