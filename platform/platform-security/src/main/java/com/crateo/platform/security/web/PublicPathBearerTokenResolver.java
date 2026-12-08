package com.crateo.platform.security.web;

import static com.crateo.platform.security.SecurityConstants.FIELD_HEADER_RESOLVER;
import static com.crateo.platform.security.SecurityConstants.FIELD_PUBLIC_PATHS;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * Reads the bearer token from the {@code Authorization} header, except on public paths, where any token is ignored.
 * Without this, a client that sends its expired access token to sign-in or refresh would get a {@code 401} on the very
 * call meant to fix that.
 *
 * <p>A class, not a record: it is a service, and a record would expose its matcher and header resolver through an
 * accessor and give it meaningless {@code equals} and {@code toString}.
 */
@SuppressWarnings("ClassCanBeRecord")
public class PublicPathBearerTokenResolver implements BearerTokenResolver {

    private final RequestMatcher publicPaths;
    private final BearerTokenResolver headerResolver;

    /**
     * Creates the resolver.
     *
     * @param publicPaths    matches the requests open without a token
     * @param headerResolver reads the token from the {@code Authorization} header elsewhere
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when an argument is null
     */
    public PublicPathBearerTokenResolver(@NotNull RequestMatcher publicPaths,
                                         @NotNull BearerTokenResolver headerResolver) {
        Guards.requireNonNull(publicPaths, FIELD_PUBLIC_PATHS);
        Guards.requireNonNull(headerResolver, FIELD_HEADER_RESOLVER);
        this.publicPaths = publicPaths;
        this.headerResolver = headerResolver;
    }

    /**
     * Returns the request's bearer token, or {@code null} on a public path or when there is none.
     *
     * @param request the request
     * @return the token, or {@code null}
     */
    @Override
    public @Nullable String resolve(HttpServletRequest request) {
        return publicPaths.matches(request) ? null : headerResolver.resolve(request);
    }
}
