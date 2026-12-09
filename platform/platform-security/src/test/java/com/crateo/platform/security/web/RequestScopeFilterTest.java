package com.crateo.platform.security.web;

import static com.crateo.platform.security.SecurityConstants.MDC_BUSINESS_ID;
import static com.crateo.platform.security.SecurityConstants.MDC_USER_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.BUSINESS_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.TENANT;
import static com.crateo.platform.security.testsupport.SecurityFixtures.USER_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.authentication;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.core.tenant.TenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Tests that an authenticated request runs as its business with its user and business in the logging context, that
 * both are cleared afterwards even when the request fails, and that the chain's own exceptions come out unchanged.
 */
class RequestScopeFilterTest {

    private static final String IO_FAILURE = "connection reset";
    private static final String SERVLET_FAILURE = "servlet failed";

    private final RequestScopeFilter requestScopeFilter = new RequestScopeFilter();
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    /**
     * Clears the security context, so no test sees another's user.
     */
    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    /**
     * Verifies the rest of the chain runs as the token's business, with its IDs in the logging context, and both are
     * gone once the request ends.
     *
     * @throws Exception when the filter fails
     */
    @Test
    void authenticatedRequestRunsAsItsBusiness() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(authentication());
        AtomicBoolean ran = new AtomicBoolean();

        requestScopeFilter.doFilter(request, response, (req, res) -> {
            assertThat(TenantContext.current()).isEqualTo(TENANT);
            assertThat(MDC.get(MDC_BUSINESS_ID)).isEqualTo(BUSINESS_ID.toString());
            assertThat(MDC.get(MDC_USER_ID)).isEqualTo(USER_ID.toString());
            ran.set(true);
        });

        assertThat(ran).isTrue();
        assertScopeCleared();
    }

    /**
     * Verifies a request without a token runs with no tenant and no IDs in the logging context.
     *
     * @throws Exception when the filter fails
     */
    @Test
    void unauthenticatedRequestHasNoTenant() throws Exception {
        AtomicBoolean ran = new AtomicBoolean();

        requestScopeFilter.doFilter(request, response, (req, res) -> {
            assertScopeCleared();
            ran.set(true);
        });

        assertThat(ran).isTrue();
    }

    /**
     * Verifies an {@code IOException} of the chain comes out as the same exception, and the scope is cleared.
     */
    @Test
    void chainIoExceptionIsRethrownUnchanged() {
        SecurityContextHolder.getContext().setAuthentication(authentication());
        IOException failure = new IOException(IO_FAILURE);

        assertThatThrownBy(() -> requestScopeFilter.doFilter(request, response, failingChain(failure)))
                .isSameAs(failure);
        assertScopeCleared();
    }

    /**
     * Verifies a {@code ServletException} of the chain comes out as the same exception, and the scope is cleared.
     */
    @Test
    void chainServletExceptionIsRethrownUnchanged() {
        SecurityContextHolder.getContext().setAuthentication(authentication());
        ServletException failure = new ServletException(SERVLET_FAILURE);

        assertThatThrownBy(() -> requestScopeFilter.doFilter(request, response, failingChain(failure)))
                .isSameAs(failure);
        assertScopeCleared();
    }

    /**
     * Verifies a runtime exception of the chain passes through, and the scope is cleared.
     */
    @Test
    void chainRuntimeExceptionPassesThrough() {
        SecurityContextHolder.getContext().setAuthentication(authentication());
        IllegalStateException failure = new IllegalStateException(SERVLET_FAILURE);

        assertThatThrownBy(() -> requestScopeFilter.doFilter(request, response, (req, res) -> {
            throw failure;
        })).isSameAs(failure);
        assertScopeCleared();
    }

    /**
     * Returns a chain that throws {@code failure}.
     *
     * @param failure the checked exception to throw
     * @return the chain
     */
    private static FilterChain failingChain(Exception failure) {
        return (req, res) -> {
            if (failure instanceof IOException ioException) {
                throw ioException;
            }
            throw (ServletException) failure;
        };
    }

    /**
     * Asserts there is no tenant scope and no request IDs in the logging context.
     */
    private static void assertScopeCleared() {
        assertThat(TenantContext.currentIfPresent()).isEmpty();
        assertThat(TenantContext.isSystem()).isFalse();
        assertThat(MDC.get(MDC_BUSINESS_ID)).isNull();
        assertThat(MDC.get(MDC_USER_ID)).isNull();
    }
}
