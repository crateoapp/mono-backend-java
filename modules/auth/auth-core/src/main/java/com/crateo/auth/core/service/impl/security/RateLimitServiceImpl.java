package com.crateo.auth.core.service.impl.security;

import static com.crateo.auth.core.constant.security.RateLimitConstants.BUSINESS_BUCKET_KEY_FORMAT;
import static com.crateo.auth.core.constant.security.RateLimitConstants.DETAIL_TOO_MANY_ATTEMPTS;
import static com.crateo.auth.core.constant.security.RateLimitConstants.FAILURES_KEY_FORMAT;
import static com.crateo.auth.core.constant.security.RateLimitConstants.IP_BUCKET_KEY_FORMAT;
import static com.crateo.auth.core.constant.security.RateLimitConstants.ONE_TOKEN;
import static com.crateo.auth.core.constant.security.RateLimitConstants.RESEND_CAPACITY;
import static com.crateo.auth.core.constant.security.RateLimitConstants.RESEND_KEY_FORMAT;

import com.crateo.auth.core.component.RateLimitBuckets;
import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.security.ResendSlot;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.util.ClientIps;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.util.Sha256;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.BucketExceptions.BucketExecutionException;
import io.github.bucket4j.ConsumptionProbe;
import io.lettuce.core.RedisException;
import java.time.Duration;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The {@code RateLimitService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class RateLimitServiceImpl implements RateLimitService {

    private static final Logger log = LoggerFactory.getLogger(RateLimitServiceImpl.class);

    private final RateLimitBuckets rateLimitBuckets;
    private final BucketConfiguration ipLimit;
    private final BucketConfiguration failureLimit;
    private final BucketConfiguration resendLimit;
    private final BucketConfiguration inviteLimit;
    private final Duration resendCooldown;

    /**
     * Creates the limiter from {@code crateo.auth.rate-limit} (invites included) and
     * {@code crateo.auth.email-verification}.
     *
     * @param rateLimitBuckets the shared buckets in Redis
     * @param properties       the auth settings
     */
    public RateLimitServiceImpl(RateLimitBuckets rateLimitBuckets, AuthProperties properties) {
        AuthProperties.RateLimit limits = properties.rateLimit();
        this.rateLimitBuckets = rateLimitBuckets;
        this.ipLimit = limit(limits.ipCapacity(), limits.ipRefillPeriod());
        this.failureLimit = limit(limits.maxFailures(), limits.lockout());
        this.resendCooldown = properties.emailVerification().resendCooldown();
        this.resendLimit = limit(RESEND_CAPACITY, resendCooldown);
        this.inviteLimit = limit(limits.inviteCapacity(), limits.inviteRefill());
    }

    @Override
    public void requireIpAllowed(RateLimitScope scope, String clientIp) {
        String key = String.format(IP_BUCKET_KEY_FORMAT, scope.name(), ClientIps.limitKey(clientIp));
        if (!allowedUnlessRedisFails(() -> rateLimitBuckets.bucket(key, ipLimit).tryConsume(ONE_TOKEN))) {
            log.info("Refused a {} request: its IP is over the limit", scope);
            throw tooManyAttempts();
        }
    }

    @Override
    public void requireInviteAllowed(UUID businessId) {
        String key = String.format(BUSINESS_BUCKET_KEY_FORMAT, RateLimitScope.INVITE.name(), businessId);
        if (!allowedUnlessRedisFails(() -> rateLimitBuckets.bucket(key, inviteLimit).tryConsume(ONE_TOKEN))) {
            log.info("Refused an invite: business {} is over its invite limit", businessId);
            throw tooManyAttempts();
        }
    }

    @Override
    public void reserveAttempt(String email) {
        String key = failuresKey(email);
        if (!allowedUnlessRedisFails(() -> rateLimitBuckets.bucket(key, failureLimit).tryConsume(ONE_TOKEN))) {
            log.info("Refused a sign-in: the email is locked after repeated failures");
            throw tooManyAttempts();
        }
    }

    @Override
    public void refundAttempt(String email) {
        String key = failuresKey(email);
        unlessRedisFails(() -> rateLimitBuckets.bucket(key, failureLimit).addTokens(ONE_TOKEN));
    }

    @Override
    public void clearFailures(String email) {
        String key = failuresKey(email);
        unlessRedisFails(() -> rateLimitBuckets.remove(key));
    }

    @Override
    public ResendSlot reserveResend(String email) {
        String key = resendKey(email);
        return callUnlessRedisFails(() -> {
            ConsumptionProbe probe = rateLimitBuckets.bucket(key, resendLimit).tryConsumeAndReturnRemaining(ONE_TOKEN);
            return probe.isConsumed()
                    ? new ResendSlot(true, resendCooldown)
                    : new ResendSlot(false, Duration.ofNanos(probe.getNanosToWaitForRefill()));
        }, new ResendSlot(false, resendCooldown));
    }

    @Override
    public void restartResendCooldown(String email) {
        String key = resendKey(email);
        unlessRedisFails(() -> {
            rateLimitBuckets.remove(key);
            rateLimitBuckets.bucket(key, resendLimit).tryConsume(ONE_TOKEN);
        });
    }

    /**
     * Builds a bucket that holds {@code capacity} tokens and refills them all, smoothly, over {@code period}.
     *
     * @param capacity tokens in a full bucket
     * @param period   time to refill an empty bucket
     * @return the bucket configuration
     */
    private static BucketConfiguration limit(int capacity, Duration period) {
        return BucketConfiguration.builder()
                .addLimit(limit -> limit.capacity(capacity).refillGreedy(capacity, period))
                .build();
    }

    /**
     * Runs one Redis check, and answers {@code fallback} when Redis fails: the answer that lets the request go
     * ahead, except for {@code reserveResend}, whose fallback sends nothing. A {@code LinkageError} (Bucket4j calling
     * a Lettuce method the runtime version no longer has) is treated the same way but logged as an error: it is a
     * build problem that keeps rate limiting off until fixed, and must not turn every sign-in into a {@code 500}.
     *
     * @param check    the check
     * @param fallback the answer when Redis failed
     * @param <T>      the answer's type
     * @return the check's answer, or {@code fallback} when Redis failed
     */
    private static <T> T callUnlessRedisFails(Supplier<T> check, T fallback) {
        try {
            return check.get();
        } catch (RedisException | BucketExecutionException e) {
            log.warn("Rate limit check skipped, Redis is unavailable: {}", e.toString());
            return fallback;
        } catch (LinkageError e) {
            log.error("Rate limit check skipped, Bucket4j and Lettuce versions are incompatible: {}", e.toString());
            return fallback;
        }
    }

    /**
     * Runs one Redis check through {@code callUnlessRedisFails}, and treats a Redis failure as allowed. Returns a
     * primitive {@code boolean}, so callers' conditions never test a boxed {@code Boolean}; the boxed answer is never
     * null, since {@code check} gives a primitive and the fallback is {@code TRUE}.
     *
     * @param check the check; {@code true} means the request may go ahead
     * @return the check's answer, or {@code true} when Redis failed
     */
    private static boolean allowedUnlessRedisFails(BooleanSupplier check) {
        return callUnlessRedisFails(check::getAsBoolean, Boolean.TRUE);
    }

    /**
     * Runs one Redis update, and skips it when Redis fails: a lost refund or reset only leaves the bucket emptier
     * until it refills.
     *
     * @param update the update
     */
    private static void unlessRedisFails(Runnable update) {
        allowedUnlessRedisFails(() -> {
            update.run();
            return true;
        });
    }

    /**
     * Returns the failure bucket key of {@code email}, keyed by its SHA-256 so no address sits in Redis.
     *
     * @param email the normalised address
     * @return the key
     */
    private static String failuresKey(String email) {
        return String.format(FAILURES_KEY_FORMAT, Sha256.hex(email));
    }

    /**
     * Returns the verification-email cooldown key of {@code email}, keyed by its SHA-256 so no address sits in Redis.
     *
     * @param email the normalised address
     * @return the key
     */
    private static String resendKey(String email) {
        return String.format(RESEND_KEY_FORMAT, Sha256.hex(email));
    }

    /**
     * Returns the error for a refused request: the same for a busy IP and a locked email.
     *
     * @return the exception to throw
     */
    private static CrateoException tooManyAttempts() {
        return new CrateoException(CommonErrorCode.RATE_LIMITED, DETAIL_TOO_MANY_ATTEMPTS);
    }
}
