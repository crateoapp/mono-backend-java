package com.crateo.auth.core.component;

import static com.crateo.auth.core.AuthTestFixtures.ACCESS_TTL;
import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.properties;
import static com.crateo.auth.core.constant.session.TokenConstants.AUTH_VERSION_WRITE_TIMEOUT_MILLIS;
import static com.crateo.platform.core.cache.CacheConstants.CACHE_KEY_FORMAT;
import static com.crateo.platform.core.cache.CacheConstants.CACHE_KEY_PREFIX;
import static com.crateo.platform.security.SecurityConstants.AUTH_VERSION_KEY_FORMAT;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.cache.CachingTemplateService;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;

/**
 * Unit tests for {@code AuthVersionStore}: the key, lifetime and timeout of the monotonic write, and a failed write
 * that is logged rather than thrown.
 */
class AuthVersionStoreTest {

    private static final Duration WRITE_TIMEOUT = Duration.ofMillis(AUTH_VERSION_WRITE_TIMEOUT_MILLIS);

    /** Real {@code getKey}, so the key under test is the one {@code AuthVersionCheck} reads. */
    private final CachingTemplateService cachingTemplateService =
            mock(CachingTemplateService.class, Answers.CALLS_REAL_METHODS);
    private final AuthVersionStore authVersionStore = new AuthVersionStore(properties(), cachingTemplateService);

    private final UUID userId = Ids.newId();
    private final String key = String.format(CACHE_KEY_FORMAT, CACHE_KEY_PREFIX,
            String.format(AUTH_VERSION_KEY_FORMAT, userId));

    /**
     * Verifies {@code raise} writes the version under the user's key, only if greater, for one access-token lifetime.
     */
    @Test
    void raisesVersionForAccessTokenLifetime() {
        when(cachingTemplateService.setIfGreater(AUTH_VERSION, key, ACCESS_TTL, WRITE_TIMEOUT)).thenReturn(true);

        authVersionStore.raise(userId, AUTH_VERSION);

        verify(cachingTemplateService).setIfGreater(AUTH_VERSION, key, ACCESS_TTL, WRITE_TIMEOUT);
    }

    /**
     * Verifies a failed Redis write is not thrown.
     */
    @Test
    void failedWriteIsNotThrown() {
        when(cachingTemplateService.setIfGreater(AUTH_VERSION, key, ACCESS_TTL, WRITE_TIMEOUT)).thenReturn(false);

        assertThatNoException().isThrownBy(() -> authVersionStore.raise(userId, AUTH_VERSION));
    }
}
