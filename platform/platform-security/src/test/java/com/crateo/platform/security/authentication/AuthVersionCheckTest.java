package com.crateo.platform.security.authentication;

import static com.crateo.platform.security.SecurityConstants.AUTH_VERSION_KEY_FORMAT;
import static com.crateo.platform.security.SecurityConstants.MSG_TOKEN_REVOKED;
import static com.crateo.platform.security.testsupport.SecurityFixtures.AUTH_VERSION;
import static com.crateo.platform.security.testsupport.SecurityFixtures.USER_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.expectValidationFailure;
import static com.crateo.platform.security.testsupport.SecurityFixtures.principal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import reactor.core.publisher.Mono;

/**
 * Tests the immediate-revocation check: a newer stored version refuses the token; no version, an equal or older one,
 * a disabled check, or a Redis that can't answer in time accepts it.
 */
class AuthVersionCheckTest {

    private static final String KEY = String.format(AUTH_VERSION_KEY_FORMAT, USER_ID);
    private static final String NEWER = String.valueOf(AUTH_VERSION + 1);
    private static final String SAME = String.valueOf(AUTH_VERSION);
    private static final String OLDER = String.valueOf(AUTH_VERSION - 1);
    private static final String NOT_A_NUMBER = "abc";
    private static final String REDIS_DOWN = "Redis is down";
    /** Short, so the test that waits it out stays fast. */
    private static final Duration TIMEOUT = Duration.ofMillis(50);

    private ReactiveStringRedisTemplate redis;
    private ReactiveValueOperations<String, String> values;

    /**
     * Mocks Redis's value operations.
     */
    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redis = mock(ReactiveStringRedisTemplate.class);
        values = mock(ReactiveValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
    }

    /**
     * Verifies a token issued before AuthModule bumped the user's version is refused.
     */
    @Test
    void newerStoredVersionRefusesToken() {
        when(values.get(KEY)).thenReturn(Mono.just(NEWER));
        AuthVersionCheck check = enabledCheck();
        CrateoPrincipal principal = principal();

        assertThatThrownBy(() -> check.requireCurrent(principal))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessage(MSG_TOKEN_REVOKED);
    }

    /**
     * Lists Redis answers that accept the token.
     *
     * @return the answer: an equal or older version, or none stored
     */
    static Stream<Arguments> acceptedVersions() {
        return Stream.of(Arguments.of(Mono.just(SAME)), Arguments.of(Mono.just(OLDER)), Arguments.of(Mono.empty()));
    }

    /**
     * Verifies an equal or older stored version, or none at all, accepts the token.
     *
     * @param stored Redis's answer
     */
    @ParameterizedTest
    @MethodSource("acceptedVersions")
    void currentTokenIsAccepted(Mono<String> stored) {
        when(values.get(KEY)).thenReturn(stored);
        AuthVersionCheck check = enabledCheck();
        CrateoPrincipal principal = principal();

        assertThatCode(() -> check.requireCurrent(principal)).doesNotThrowAnyException();
    }

    /**
     * Lists the ways Redis can fail to answer.
     *
     * @return the failure the Redis read ends with
     */
    static Stream<Arguments> unanswerable() {
        return Stream.of(
                Arguments.of(new RedisConnectionFailureException(REDIS_DOWN)),
                Arguments.of(new QueryTimeoutException(REDIS_DOWN)));
    }

    /**
     * Verifies the token is accepted, falling back to its lifetime, when Redis is down or reports a timeout.
     *
     * @param failure the failure the Redis read ends with
     */
    @ParameterizedTest
    @MethodSource("unanswerable")
    void redisFailureAcceptsToken(RuntimeException failure) {
        when(values.get(KEY)).thenReturn(Mono.error(failure));
        AuthVersionCheck check = enabledCheck();
        CrateoPrincipal principal = principal();

        assertThatCode(() -> check.requireCurrent(principal)).doesNotThrowAnyException();
    }

    /**
     * Verifies a Redis that never answers costs the request no more than the timeout: the read is cancelled and the
     * token accepted.
     */
    @Test
    void slowRedisIsCancelledAndAcceptsToken() {
        AtomicBoolean cancelled = new AtomicBoolean();
        when(values.get(KEY)).thenReturn(Mono.<String>never().doOnCancel(() -> cancelled.set(true)));
        AuthVersionCheck check = enabledCheck();
        CrateoPrincipal principal = principal();

        assertThatCode(() -> check.requireCurrent(principal)).doesNotThrowAnyException();
        assertThat(cancelled).isTrue();
    }

    /**
     * Verifies a stored value that isn't a number is treated like a Redis failure: the token is accepted.
     */
    @Test
    void malformedStoredVersionAcceptsToken() {
        when(values.get(KEY)).thenReturn(Mono.just(NOT_A_NUMBER));
        AuthVersionCheck check = enabledCheck();
        CrateoPrincipal principal = principal();

        assertThatCode(() -> check.requireCurrent(principal)).doesNotThrowAnyException();
    }

    /**
     * Verifies a disabled check accepts every token without asking Redis.
     */
    @Test
    void disabledCheckDoesNotAskRedis() {
        AuthVersionCheck check = new AuthVersionCheck(redis, false, TIMEOUT);
        CrateoPrincipal principal = principal();

        assertThatCode(() -> check.requireCurrent(principal)).doesNotThrowAnyException();
        verifyNoInteractions(redis);
    }

    /**
     * Verifies null arguments, and a zero timeout that would silently turn revocation off, are refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void invalidArgumentsAreRefused() {
        AuthVersionCheck check = enabledCheck();

        expectValidationFailure(() -> new AuthVersionCheck(null, true, TIMEOUT));
        expectValidationFailure(() -> new AuthVersionCheck(redis, true, null));
        expectValidationFailure(() -> new AuthVersionCheck(redis, true, Duration.ZERO));
        expectValidationFailure(() -> check.requireCurrent(null));
    }

    /**
     * Creates an enabled check on the mocked Redis.
     *
     * @return the check
     */
    private AuthVersionCheck enabledCheck() {
        return new AuthVersionCheck(redis, true, TIMEOUT);
    }
}
