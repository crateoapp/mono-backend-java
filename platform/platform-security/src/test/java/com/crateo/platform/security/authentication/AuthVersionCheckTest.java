package com.crateo.platform.security.authentication;

import static com.crateo.platform.security.SecurityConstants.AUTH_VERSION_KEY_FORMAT;
import static com.crateo.platform.security.SecurityConstants.MSG_TOKEN_REVOKED;
import static com.crateo.platform.security.testsupport.SecurityFixtures.AUTH_VERSION;
import static com.crateo.platform.security.testsupport.SecurityFixtures.USER_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.expectValidationFailure;
import static com.crateo.platform.security.testsupport.SecurityFixtures.principal;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

/**
 * Tests the immediate-revocation check: a newer stored version refuses the token; no version, an equal or older one,
 * a disabled check, or a Redis that can't answer accepts it.
 */
class AuthVersionCheckTest {

    private static final String KEY = String.format(AUTH_VERSION_KEY_FORMAT, USER_ID);
    private static final String NEWER = String.valueOf(AUTH_VERSION + 1);
    private static final String SAME = String.valueOf(AUTH_VERSION);
    private static final String OLDER = String.valueOf(AUTH_VERSION - 1);
    private static final String NOT_A_NUMBER = "abc";
    private static final String REDIS_DOWN = "Redis is down";

    private StringRedisTemplate redis;
    private ValueOperations<String, String> values;

    /**
     * Mocks Redis's value operations.
     */
    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
    }

    /**
     * Verifies a token issued before AuthModule bumped the user's version is refused.
     */
    @Test
    void newerStoredVersionRefusesToken() {
        when(values.get(KEY)).thenReturn(NEWER);
        AuthVersionCheck check = new AuthVersionCheck(redis, true);
        CrateoPrincipal principal = principal();

        assertThatThrownBy(() -> check.requireCurrent(principal))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessage(MSG_TOKEN_REVOKED);
    }

    /**
     * Lists stored values that accept the token.
     *
     * @return the stored value, or {@code null} for none
     */
    static Stream<Arguments> acceptedVersions() {
        return Stream.of(Arguments.of(SAME), Arguments.of(OLDER), Arguments.of((Object) null));
    }

    /**
     * Verifies an equal or older stored version, or none at all, accepts the token.
     *
     * @param stored the stored version
     */
    @ParameterizedTest
    @MethodSource("acceptedVersions")
    void currentTokenIsAccepted(String stored) {
        when(values.get(KEY)).thenReturn(stored);
        AuthVersionCheck check = new AuthVersionCheck(redis, true);
        CrateoPrincipal principal = principal();

        assertThatCode(() -> check.requireCurrent(principal)).doesNotThrowAnyException();
    }

    /**
     * Lists the ways Redis can fail to answer.
     *
     * @return the exception the Redis read throws
     */
    static Stream<Arguments> unanswerable() {
        return Stream.of(
                Arguments.of(new RedisConnectionFailureException(REDIS_DOWN)),
                Arguments.of(new QueryTimeoutException(REDIS_DOWN)));
    }

    /**
     * Verifies the token is accepted, falling back to its lifetime, when Redis is down or too slow.
     *
     * @param failure what the Redis read throws
     */
    @ParameterizedTest
    @MethodSource("unanswerable")
    void redisFailureAcceptsToken(RuntimeException failure) {
        when(values.get(KEY)).thenThrow(failure);
        AuthVersionCheck check = new AuthVersionCheck(redis, true);
        CrateoPrincipal principal = principal();

        assertThatCode(() -> check.requireCurrent(principal)).doesNotThrowAnyException();
    }

    /**
     * Verifies a stored value that isn't a number is treated like a Redis failure: the token is accepted.
     */
    @Test
    void malformedStoredVersionAcceptsToken() {
        when(values.get(KEY)).thenReturn(NOT_A_NUMBER);
        AuthVersionCheck check = new AuthVersionCheck(redis, true);
        CrateoPrincipal principal = principal();

        assertThatCode(() -> check.requireCurrent(principal)).doesNotThrowAnyException();
    }

    /**
     * Verifies a disabled check accepts every token without asking Redis.
     */
    @Test
    void disabledCheckDoesNotAskRedis() {
        AuthVersionCheck check = new AuthVersionCheck(redis, false);
        CrateoPrincipal principal = principal();

        assertThatCode(() -> check.requireCurrent(principal)).doesNotThrowAnyException();
        verifyNoInteractions(redis);
    }

    /**
     * Verifies null arguments are refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void nullArgumentsAreRefused() {
        AuthVersionCheck check = new AuthVersionCheck(redis, true);

        expectValidationFailure(() -> new AuthVersionCheck(null, true));
        expectValidationFailure(() -> check.requireCurrent(null));
    }
}
