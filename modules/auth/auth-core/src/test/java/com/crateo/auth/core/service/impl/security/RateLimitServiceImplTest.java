package com.crateo.auth.core.service.impl.security;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.SIGN_IN_URL;
import static com.crateo.auth.core.AuthTestFixtures.assertCrateoFailure;
import static com.crateo.auth.core.AuthTestFixtures.boundProperties;
import static com.crateo.auth.core.constant.security.RateLimitConstants.BUSINESS_BUCKET_KEY_FORMAT;
import static com.crateo.auth.core.constant.security.RateLimitConstants.DETAIL_TOO_MANY_ATTEMPTS;
import static com.crateo.auth.core.constant.security.RateLimitConstants.FAILURES_KEY_FORMAT;
import static com.crateo.auth.core.constant.security.RateLimitConstants.IP_BUCKET_KEY_FORMAT;
import static com.crateo.auth.core.constant.security.RateLimitConstants.ONE_TOKEN;
import static com.crateo.auth.core.constant.security.RateLimitConstants.RESEND_KEY_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.component.RateLimitBuckets;
import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.security.ResendSlot;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.core.util.Sha256;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.BucketExceptions.BucketExecutionException;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.BucketProxy;
import io.lettuce.core.RedisException;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/**
 * Unit tests for {@code RateLimitServiceImpl} over stubbed buckets: the per-IP, per-business and per-email keys,
 * refusal when a bucket is empty, refund and reset, the verification-email cooldown, and failing open when Redis or
 * Bucket4j fails.
 */
class RateLimitServiceImplTest {

    private static final int IP_CAPACITY = 20;
    private static final Duration IP_REFILL = Duration.ofMinutes(1);
    private static final int MAX_FAILURES = 5;
    private static final Duration LOCKOUT = Duration.ofMinutes(15);
    private static final Duration REDIS_TIMEOUT = Duration.ofMillis(500);
    private static final String REDIS_DOWN = "redis down";
    private static final RateLimitScope SCOPE = RateLimitScope.SIGN_IN;
    private static final String IP_KEY = String.format(IP_BUCKET_KEY_FORMAT, SCOPE.name(), CLIENT_IP);
    private static final String FAILURES_KEY = String.format(FAILURES_KEY_FORMAT, Sha256.hex(EMAIL));
    private static final String RESEND_KEY = String.format(RESEND_KEY_FORMAT, Sha256.hex(EMAIL));
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final Duration COOLDOWN_LEFT = Duration.ofSeconds(42);
    private static final long NO_TOKENS_LEFT = 0L;
    private static final int INVITE_CAPACITY = 30;
    private static final Duration INVITE_REFILL = Duration.ofHours(1);
    private static final UUID BUSINESS_ID = UUID.fromString("0190a1b2-0000-7000-8000-000000000002");
    private static final String INVITE_KEY =
            String.format(BUSINESS_BUCKET_KEY_FORMAT, RateLimitScope.INVITE.name(), BUSINESS_ID);

    private final RateLimitBuckets rateLimitBuckets = mock(RateLimitBuckets.class);
    private final BucketProxy bucketProxy = mock(BucketProxy.class);
    private final RateLimitServiceImpl rateLimitService = new RateLimitServiceImpl(rateLimitBuckets, properties());

    /**
     * Verifies a request passes while its IP's bucket has a token.
     */
    @Test
    void ipAllowedWhileBucketHasToken() {
        stubBucket(IP_KEY, true);

        assertThatNoException().isThrownBy(() -> rateLimitService.requireIpAllowed(SCOPE, CLIENT_IP));
    }

    /**
     * Verifies a request is refused with {@code RATE_LIMITED} once its IP's bucket is empty.
     */
    @Test
    void ipRefusedWhenBucketEmpty() {
        stubBucket(IP_KEY, false);

        assertCrateoFailure(() -> rateLimitService.requireIpAllowed(SCOPE, CLIENT_IP), CommonErrorCode.RATE_LIMITED,
                DETAIL_TOO_MANY_ATTEMPTS);
    }

    /**
     * Verifies an invite passes while its business's bucket has a token.
     */
    @Test
    void inviteAllowedWhileBusinessBucketHasToken() {
        stubBucket(INVITE_KEY, true);

        assertThatNoException().isThrownBy(() -> rateLimitService.requireInviteAllowed(BUSINESS_ID));
    }

    /**
     * Verifies an invite is refused with {@code RATE_LIMITED} once its business's bucket is empty.
     */
    @Test
    void inviteRefusedWhenBusinessBucketEmpty() {
        stubBucket(INVITE_KEY, false);

        assertCrateoFailure(() -> rateLimitService.requireInviteAllowed(BUSINESS_ID), CommonErrorCode.RATE_LIMITED,
                DETAIL_TOO_MANY_ATTEMPTS);
    }

    /**
     * Verifies a sign-in attempt is reserved from the email's bucket, keyed by its hash, never the email itself.
     */
    @Test
    void attemptReservedWhileEmailHasTokens() {
        stubBucket(FAILURES_KEY, true);

        assertThatNoException().isThrownBy(() -> rateLimitService.reserveAttempt(EMAIL));
    }

    /**
     * Verifies a sign-in is refused with {@code RATE_LIMITED} once the email has no attempts left.
     */
    @Test
    void attemptRefusedWhenEmailLocked() {
        stubBucket(FAILURES_KEY, false);

        assertCrateoFailure(() -> rateLimitService.reserveAttempt(EMAIL), CommonErrorCode.RATE_LIMITED,
                DETAIL_TOO_MANY_ATTEMPTS);
    }

    /**
     * Verifies {@code refundAttempt} gives the email's token back and {@code clearFailures} removes its bucket.
     */
    @Test
    void refundAndClearUpdateEmailBucket() {
        when(rateLimitBuckets.bucket(eq(FAILURES_KEY), any(BucketConfiguration.class))).thenReturn(bucketProxy);

        rateLimitService.refundAttempt(EMAIL);
        rateLimitService.clearFailures(EMAIL);

        verify(bucketProxy).addTokens(ONE_TOKEN);
        verify(rateLimitBuckets).remove(FAILURES_KEY);
    }

    /**
     * Verifies checks fail open when Redis is unreachable, so an outage never locks everyone out.
     */
    @Test
    void failsOpenWhenRedisFails() {
        when(rateLimitBuckets.bucket(anyString(), any(BucketConfiguration.class)))
                .thenThrow(new RedisException(REDIS_DOWN));
        doThrow(new RedisException(REDIS_DOWN)).when(rateLimitBuckets).remove(FAILURES_KEY);

        assertThatNoException().isThrownBy(() -> {
            rateLimitService.requireIpAllowed(SCOPE, CLIENT_IP);
            rateLimitService.requireInviteAllowed(BUSINESS_ID);
            rateLimitService.reserveAttempt(EMAIL);
            rateLimitService.refundAttempt(EMAIL);
            rateLimitService.clearFailures(EMAIL);
        });
    }

    /**
     * Verifies checks fail open when a Bucket4j command fails.
     */
    @Test
    void failsOpenWhenBucketCommandFails() {
        when(rateLimitBuckets.bucket(eq(IP_KEY), any(BucketConfiguration.class))).thenReturn(bucketProxy);
        when(bucketProxy.tryConsume(ONE_TOKEN)).thenThrow(new BucketExecutionException(new RedisException(REDIS_DOWN)));

        assertThatNoException().isThrownBy(() -> rateLimitService.requireIpAllowed(SCOPE, CLIENT_IP));
    }

    /**
     * Verifies checks fail open when Bucket4j and Lettuce are binary-incompatible, rather than failing every sign-in.
     */
    @Test
    void failsOpenOnLinkageError() {
        when(rateLimitBuckets.bucket(eq(IP_KEY), any(BucketConfiguration.class))).thenThrow(new NoSuchMethodError());

        assertThatNoException().isThrownBy(() -> rateLimitService.requireIpAllowed(SCOPE, CLIENT_IP));
    }

    /**
     * Verifies a free resend slot is taken, keyed by the email's hash, and the next one is a full cooldown away.
     */
    @Test
    void resendSlotTakenWhenFree() {
        stubResendProbe(ConsumptionProbe.consumed(NO_TOKENS_LEFT, RESEND_COOLDOWN.toNanos()));

        assertThat(rateLimitService.reserveResend(EMAIL)).isEqualTo(new ResendSlot(true, RESEND_COOLDOWN));
    }

    /**
     * Verifies a resend slot already taken is refused, with what is left of the cooldown.
     */
    @Test
    void resendSlotRefusedWithWaitLeft() {
        stubResendProbe(ConsumptionProbe.rejected(NO_TOKENS_LEFT, COOLDOWN_LEFT.toNanos(), COOLDOWN_LEFT.toNanos()));

        assertThat(rateLimitService.reserveResend(EMAIL)).isEqualTo(new ResendSlot(false, COOLDOWN_LEFT));
    }

    /**
     * Verifies the resend slot counts as not taken, with a full cooldown to wait, when Redis fails: unlike the other
     * checks, nothing would then limit the emails one address receives.
     */
    @Test
    void resendSlotRefusedWhenRedisFails() {
        when(rateLimitBuckets.bucket(eq(RESEND_KEY), any(BucketConfiguration.class)))
                .thenThrow(new RedisException(REDIS_DOWN));

        assertThat(rateLimitService.reserveResend(EMAIL)).isEqualTo(new ResendSlot(false, RESEND_COOLDOWN));
    }

    /**
     * Verifies restarting the cooldown forgets the email's slot before taking it again, so the cooldown runs from now.
     */
    @Test
    void restartForgetsThenTakesSlot() {
        when(rateLimitBuckets.bucket(eq(RESEND_KEY), any(BucketConfiguration.class))).thenReturn(bucketProxy);
        InOrder inOrder = inOrder(rateLimitBuckets, bucketProxy);

        rateLimitService.restartResendCooldown(EMAIL);

        inOrder.verify(rateLimitBuckets).remove(RESEND_KEY);
        inOrder.verify(bucketProxy).tryConsume(ONE_TOKEN);
    }

    /**
     * Verifies restarting the cooldown is skipped, not thrown, when Redis fails.
     */
    @Test
    void restartSkippedWhenRedisFails() {
        doThrow(new RedisException(REDIS_DOWN)).when(rateLimitBuckets).remove(RESEND_KEY);

        assertThatNoException().isThrownBy(() -> rateLimitService.restartResendCooldown(EMAIL));
    }

    /**
     * Makes the email's resend bucket answer {@code probe} to a one-token consume.
     *
     * @param probe the bucket's answer
     */
    private void stubResendProbe(ConsumptionProbe probe) {
        when(rateLimitBuckets.bucket(eq(RESEND_KEY), any(BucketConfiguration.class))).thenReturn(bucketProxy);
        when(bucketProxy.tryConsumeAndReturnRemaining(ONE_TOKEN)).thenReturn(probe);
    }

    /**
     * Makes the bucket for {@code key} answer {@code allowed} to a one-token consume.
     *
     * @param key     the bucket key
     * @param allowed whether a token is left
     */
    private void stubBucket(String key, boolean allowed) {
        when(rateLimitBuckets.bucket(eq(key), any(BucketConfiguration.class))).thenReturn(bucketProxy);
        when(bucketProxy.tryConsume(ONE_TOKEN)).thenReturn(allowed);
    }

    /**
     * Returns auth settings carrying only the rate-limit group.
     *
     * @return the settings
     */
    private static AuthProperties properties() {
        AuthProperties properties = mock(AuthProperties.class);
        when(properties.rateLimit()).thenReturn(
                new AuthProperties.RateLimit(IP_CAPACITY, IP_REFILL, MAX_FAILURES, LOCKOUT, REDIS_TIMEOUT,
                        INVITE_CAPACITY, INVITE_REFILL));
        when(properties.emailVerification()).thenReturn(new AuthProperties.EmailVerification(RESEND_COOLDOWN,
                boundProperties(Map.of()).emailVerification().executor(), SIGN_IN_URL));
        return properties;
    }
}
