package com.crateo.platform.security.authentication;

import static com.crateo.platform.core.cache.CacheConstants.MIN_CACHE_TIMEOUT_MILLIS;
import static com.crateo.platform.security.SecurityConstants.MSG_TOKEN_REVOKED;
import static com.crateo.platform.security.testsupport.SecurityFixtures.AUTH_VERSION;
import static com.crateo.platform.security.testsupport.SecurityFixtures.USER_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.expectValidationFailure;
import static com.crateo.platform.security.testsupport.SecurityFixtures.principal;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.platform.core.cache.CachingTemplateService;
import java.time.Duration;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

/**
 * Tests the immediate-revocation check against a mocked {@code CachingTemplateService}: a newer stored version refuses
 * the token; no version (none stored, or a cache that can't answer), an equal or older one, or a disabled check
 * accepts it. How Redis failures, timeouts and unreadable values become an empty read is covered by
 * {@code RedisCachingTemplateServiceTest}.
 */
class AuthVersionCheckTest {

    /**
     * The full Redis key AuthModule writes, spelled out so the test proves {@code getKey} plus
     * {@code AUTH_VERSION_KEY_FORMAT} still produce it.
     */
    private static final String STORED_KEY_FORMAT = "crateo:auth:av:%s";
    private static final String KEY = String.format(STORED_KEY_FORMAT, USER_ID);
    private static final Duration TIMEOUT = Duration.ofMillis(50);
    private static final Duration FLOOR_TIMEOUT = Duration.ofMillis(MIN_CACHE_TIMEOUT_MILLIS);
    private static final Duration UNDER_FLOOR_TIMEOUT = Duration.ofMillis(MIN_CACHE_TIMEOUT_MILLIS - 1);

    private CachingTemplateService cachingTemplateService;

    /**
     * Mocks the cache, keeping its real {@code getKey}, which a mock would otherwise answer with {@code null}.
     */
    @BeforeEach
    void setUp() {
        cachingTemplateService = mock(CachingTemplateService.class);
        when(cachingTemplateService.getKey(anyString())).thenCallRealMethod();
    }

    /**
     * Verifies a token issued before AuthModule bumped the user's version is refused, and that the version is read
     * under the user's key with the configured timeout.
     */
    @Test
    void newerStoredVersionRefusesToken() {
        when(cachingTemplateService.get(KEY, Long.class, TIMEOUT)).thenReturn(Optional.of(AUTH_VERSION + 1));
        AuthVersionCheck authVersionCheck = enabledCheck();
        CrateoPrincipal principal = principal();

        assertThatThrownBy(() -> authVersionCheck.requireCurrent(principal))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessage(MSG_TOKEN_REVOKED);
        verify(cachingTemplateService).get(KEY, Long.class, TIMEOUT);
    }

    /**
     * Lists cache answers that accept the token.
     *
     * @return the answer: an equal or older version, or none (not stored, or the cache couldn't answer)
     */
    static Stream<Arguments> acceptedVersions() {
        return Stream.of(
                Arguments.of(Optional.of(AUTH_VERSION)),
                Arguments.of(Optional.of(AUTH_VERSION - 1)),
                Arguments.of(Optional.empty()));
    }

    /**
     * Verifies an equal or older stored version, or none at all, accepts the token.
     *
     * @param stored the cache's answer
     */
    @ParameterizedTest
    @MethodSource("acceptedVersions")
    void currentTokenIsAccepted(Optional<Long> stored) {
        when(cachingTemplateService.get(KEY, Long.class, TIMEOUT)).thenReturn(stored);
        AuthVersionCheck authVersionCheck = enabledCheck();
        CrateoPrincipal principal = principal();

        assertThatCode(() -> authVersionCheck.requireCurrent(principal)).doesNotThrowAnyException();
    }

    /**
     * Verifies a disabled check accepts every token without asking the cache.
     */
    @Test
    void disabledCheckDoesNotAskCache() {
        AuthVersionCheck authVersionCheck = new AuthVersionCheck(cachingTemplateService, false, TIMEOUT);
        CrateoPrincipal principal = principal();

        assertThatCode(() -> authVersionCheck.requireCurrent(principal)).doesNotThrowAnyException();
        verifyNoInteractions(cachingTemplateService);
    }

    /**
     * Verifies a timeout at the cache's floor is accepted.
     */
    @Test
    void floorTimeoutIsAccepted() {
        assertThatCode(() -> new AuthVersionCheck(cachingTemplateService, true, FLOOR_TIMEOUT))
                .doesNotThrowAnyException();
    }

    /**
     * Verifies a timeout under the cache's floor, which the cache would refuse on every request and so silently turn
     * revocation off, is refused at startup. The {@code null} principal check runs only through the Spring proxy, so
     * {@code MethodValidationTest} covers it.
     */
    @Test
    void underFloorTimeoutIsRefused() {
        expectValidationFailure(() -> new AuthVersionCheck(cachingTemplateService, true, UNDER_FLOOR_TIMEOUT));
    }

    /**
     * Creates an enabled check on the mocked cache.
     *
     * @return the check
     */
    private AuthVersionCheck enabledCheck() {
        return new AuthVersionCheck(cachingTemplateService, true, TIMEOUT);
    }
}
