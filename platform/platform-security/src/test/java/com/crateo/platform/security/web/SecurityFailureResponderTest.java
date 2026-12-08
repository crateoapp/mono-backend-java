package com.crateo.platform.security.web;

import static com.crateo.platform.security.SecurityConstants.BEARER_CHALLENGE;
import static com.crateo.platform.security.testsupport.SecurityFixtures.expectValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;

/**
 * Tests that refusals from the filter chain are handed to Spring MVC's exception resolver (so they get the same
 * problem response as refusals in a controller), that a {@code 401} carries a bare bearer challenge, and that a
 * refusal no handler takes still gets its status instead of an empty {@code 200}.
 */
class SecurityFailureResponderTest {

    private static final String REASON = "Jwt expired at 2026-12-08T10:15:00Z";

    private HandlerExceptionResolver exceptionResolver;
    private SecurityFailureResponder responder;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    /**
     * Creates the responder with a mocked resolver.
     */
    @BeforeEach
    void setUp() {
        exceptionResolver = mock(HandlerExceptionResolver.class);
        responder = new SecurityFailureResponder(exceptionResolver);
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    /**
     * Verifies a failed authentication gets a bare bearer challenge, without the reason, and goes to the resolver.
     *
     * @throws IOException when the response can't be written
     */
    @Test
    void authenticationFailureIsResolvedWithChallenge() throws IOException {
        BadCredentialsException failure = new BadCredentialsException(REASON);
        when(exceptionResolver.resolveException(request, response, null, failure)).thenReturn(new ModelAndView());

        responder.commence(request, response, failure);

        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo(BEARER_CHALLENGE);
        verify(exceptionResolver).resolveException(same(request), same(response), isNull(), same(failure));
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
    }

    /**
     * Verifies a denied access goes to the resolver.
     *
     * @throws IOException when the response can't be written
     */
    @Test
    void accessDeniedIsResolved() throws IOException {
        AccessDeniedException failure = new AccessDeniedException(REASON);
        when(exceptionResolver.resolveException(request, response, null, failure)).thenReturn(new ModelAndView());

        responder.handle(request, response, failure);

        verify(exceptionResolver).resolveException(same(request), same(response), isNull(), same(failure));
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isNull();
    }

    /**
     * Verifies a failed authentication that no handler takes still gets {@code 401}.
     *
     * @throws IOException when the response can't be written
     */
    @Test
    void unresolvedAuthenticationFailureGets401() throws IOException {
        responder.commence(request, response, new BadCredentialsException(REASON));

        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
    }

    /**
     * Verifies a denied access that no handler takes still gets {@code 403}.
     *
     * @throws IOException when the response can't be written
     */
    @Test
    void unresolvedAccessDeniedGets403() throws IOException {
        responder.handle(request, response, new AccessDeniedException(REASON));

        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
    }

    /**
     * Verifies a null resolver is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void nullResolverIsRefused() {
        expectValidationFailure(() -> new SecurityFailureResponder(null));
    }
}
