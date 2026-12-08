package com.crateo.platform.security.web;

import static com.crateo.platform.security.SecurityConstants.MDC_BUSINESS_ID;
import static com.crateo.platform.security.SecurityConstants.MDC_USER_ID;

import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.platform.security.authentication.CrateoAuthentication;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.Serial;
import org.slf4j.MDC;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Runs the rest of an authenticated request as the token's business (design doc §8, "Tenant context"), so Hibernate's
 * {@code @TenantId}, the outbox and every module see the right tenant, and adds {@code business_id} and
 * {@code user_id} to the logging context. Both are cleared when the request ends, even when it fails, so nothing
 * leaks to the next request on the thread.
 *
 * <p>A request without a token (a public path) gets no tenant scope, so any tenant data it touches fails instead of
 * guessing a business. Sits in the security filter chain right after the bearer-token filter and is never registered
 * with the servlet container on its own.
 */
public class RequestScopeFilter extends OncePerRequestFilter {

    /**
     * Runs the rest of the chain inside the tenant scope and logging context of the authenticated user, or as is
     * when the request is not authenticated by an access token.
     *
     * @param request  the request
     * @param response the response
     * @param chain    the rest of the filter chain
     * @throws IOException      when the rest of the chain fails with one
     * @throws ServletException when the rest of the chain fails with one
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!(SecurityContextHolder.getContext().getAuthentication() instanceof CrateoAuthentication authentication)) {
            chain.doFilter(request, response);
            return;
        }
        CrateoPrincipal principal = authentication.crateoPrincipal();
        String businessId = principal.tenant().value().toString();
        try (MDC.MDCCloseable ignoredBusiness = MDC.putCloseable(MDC_BUSINESS_ID, businessId);
             MDC.MDCCloseable ignoredUser = MDC.putCloseable(MDC_USER_ID, principal.userId().toString())
        ) {
            proceedAs(principal.tenant(), request, response, chain);
        }
    }

    /**
     * Runs the rest of the chain as {@code tenant}. {@code TenantContext} takes work that throws no checked
     * exceptions, so the chain's own are carried out of the scope wrapped and thrown again unchanged.
     *
     * @param tenant   the business to work for
     * @param request  the request
     * @param response the response
     * @param chain    the rest of the filter chain
     * @throws IOException      when the rest of the chain fails with one
     * @throws ServletException when the rest of the chain fails with one
     */
    private static void proceedAs(TenantId tenant, HttpServletRequest request, HttpServletResponse response,
                                  FilterChain chain) throws IOException, ServletException {
        try {
            TenantContext.runAs(tenant, () -> proceed(request, response, chain));
        } catch (ChainFailure failure) {
            failure.rethrow();
        }
    }

    /**
     * Runs the rest of the chain, wrapping its checked exceptions so they can leave the tenant scope.
     *
     * @param request  the request
     * @param response the response
     * @param chain    the rest of the filter chain
     * @throws ChainFailure wrapping the chain's {@code IOException} or {@code ServletException}
     */
    private static void proceed(HttpServletRequest request, HttpServletResponse response, FilterChain chain) {
        try {
            chain.doFilter(request, response);
        } catch (IOException | ServletException e) {
            throw new ChainFailure(e);
        }
    }

    /**
     * Carries an {@code IOException} or {@code ServletException} of the filter chain out of the tenant scope. Never
     * leaves this class.
     */
    private static final class ChainFailure extends RuntimeException {

        @Serial
        private static final long serialVersionUID = 1L;

        /**
         * Wraps {@code cause}.
         *
         * @param cause the chain's {@code IOException} or {@code ServletException}
         */
        ChainFailure(Exception cause) {
            super(cause);
        }

        /**
         * Throws the wrapped exception, unchanged.
         *
         * @throws IOException      when the chain failed with one
         * @throws ServletException when the chain failed with one
         */
        void rethrow() throws IOException, ServletException {
            if (getCause() instanceof IOException ioException) {
                throw ioException;
            }
            throw (ServletException) getCause();
        }
    }
}
