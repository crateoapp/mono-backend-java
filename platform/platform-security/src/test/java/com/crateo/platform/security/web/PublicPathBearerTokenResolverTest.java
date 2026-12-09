package com.crateo.platform.security.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * Tests that a token is ignored on public paths and read from the header everywhere else.
 */
class PublicPathBearerTokenResolverTest {

    private static final String TOKEN = "header-token";

    private RequestMatcher publicPaths;
    private BearerTokenResolver headerResolver;
    private PublicPathBearerTokenResolver publicPathBearerTokenResolver;
    private MockHttpServletRequest request;

    /**
     * Creates the resolver with mocked collaborators; the header always carries {@code TOKEN}.
     */
    @BeforeEach
    void setUp() {
        publicPaths = mock(RequestMatcher.class);
        headerResolver = mock(BearerTokenResolver.class);
        publicPathBearerTokenResolver = new PublicPathBearerTokenResolver(publicPaths, headerResolver);
        request = new MockHttpServletRequest();
        when(headerResolver.resolve(request)).thenReturn(TOKEN);
    }

    /**
     * Verifies a public path gets no token, without even reading the header.
     */
    @Test
    void publicPathGetsNoToken() {
        when(publicPaths.matches(request)).thenReturn(true);

        assertThat(publicPathBearerTokenResolver.resolve(request)).isNull();
        verifyNoInteractions(headerResolver);
    }

    /**
     * Verifies any other path gets the header's token.
     */
    @Test
    void otherPathGetsHeaderToken() {
        when(publicPaths.matches(request)).thenReturn(false);

        assertThat(publicPathBearerTokenResolver.resolve(request)).isEqualTo(TOKEN);
    }
}
