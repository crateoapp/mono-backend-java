package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.constant.RateLimitConstants.DETAIL_TOO_MANY_ATTEMPTS;
import static com.crateo.auth.core.constant.RateLimitConstants.FAILURES_KEY_FORMAT;
import static com.crateo.auth.core.constant.RateLimitConstants.FIELD_BUCKETS;
import static com.crateo.auth.core.constant.RateLimitConstants.FIELD_CLIENT_IP;
import static com.crateo.auth.core.constant.RateLimitConstants.FIELD_EMAIL;
import static com.crateo.auth.core.constant.RateLimitConstants.FIELD_PROPERTIES;
import static com.crateo.auth.core.constant.RateLimitConstants.FIELD_SCOPE;
import static com.crateo.auth.core.constant.RateLimitConstants.IP_BUCKET_KEY_FORMAT;
import static com.crateo.auth.core.constant.RateLimitConstants.ONE_TOKEN;

import com.crateo.auth.core.component.RateLimitBuckets;
import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.service.RateLimitService;
import com.crateo.auth.core.util.ClientIps;
import com.crateo.auth.core.util.Sha256;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.BucketExceptions.BucketExecutionException;
import io.lettuce.core.RedisException;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.function.BooleanSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The sign-in protections of design doc §8: a token bucket per IP and scope, and a lockout per email after repeated
 * failures. Both answer with the same {@code COMMON_RATE_LIMITED}, and an email with no account is counted like any
 * other, so a lockout never reveals whether an account exists.
 *
 * <p>Redis is never the source of truth: when it is down or slower than {@code crateo.auth.rate-limit.redis-timeout},
 * the request goes ahead without the check and a warning is logged. Sign-in stays available, but is unprotected from
 * brute force until Redis is back.
 *
 * <p>The constraints, {@code @Validated} and the method documentation live on {@code RateLimitService}. The
 * {@code Guards} checks remain for direct calls that bypass the proxy.
 */
@Service
public class RateLimitServiceImpl implements RateLimitService {

    private static final Logger log = LoggerFactory.getLogger(RateLimitServiceImpl.class);

    private final RateLimitBuckets buckets;
    private final BucketConfiguration ipLimit;
    private final BucketConfiguration failureLimit;

    /**
     * Creates the limiter from {@code crateo.auth.rate-limit}.
     *
     * @param buckets    the shared buckets in Redis
     * @param properties the auth settings
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public RateLimitServiceImpl(@NotNull RateLimitBuckets buckets, @NotNull AuthProperties properties) {
        Guards.requireNonNull(buckets, FIELD_BUCKETS);
        Guards.requireNonNull(properties, FIELD_PROPERTIES);
        AuthProperties.RateLimit limits = properties.rateLimit();
        this.buckets = buckets;
        this.ipLimit = limit(limits.ipCapacity(), limits.ipRefillPeriod());
        this.failureLimit = limit(limits.maxFailures(), limits.lockout());
    }

    @Override
    public void requireIpAllowed(RateLimitScope scope, String clientIp) {
        Guards.requireNonNull(scope, FIELD_SCOPE);
        Guards.requireNotBlank(clientIp, FIELD_CLIENT_IP);
        String key = String.format(IP_BUCKET_KEY_FORMAT, scope.name(), ClientIps.limitKey(clientIp));
        if (!allowedUnlessRedisFails(() -> buckets.bucket(key, ipLimit).tryConsume(ONE_TOKEN))) {
            log.info("Refused a {} request: its IP is over the limit", scope);
            throw tooManyAttempts();
        }
    }

    @Override
    public void reserveAttempt(String email) {
        Guards.requireNotBlank(email, FIELD_EMAIL);
        String key = failuresKey(email);
        if (!allowedUnlessRedisFails(() -> buckets.bucket(key, failureLimit).tryConsume(ONE_TOKEN))) {
            log.info("Refused a sign-in: the email is locked after repeated failures");
            throw tooManyAttempts();
        }
    }

    @Override
    public void refundAttempt(String email) {
        Guards.requireNotBlank(email, FIELD_EMAIL);
        String key = failuresKey(email);
        unlessRedisFails(() -> buckets.bucket(key, failureLimit).addTokens(ONE_TOKEN));
    }

    @Override
    public void clearFailures(String email) {
        Guards.requireNotBlank(email, FIELD_EMAIL);
        String key = failuresKey(email);
        unlessRedisFails(() -> buckets.remove(key));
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
     * Runs one Redis check, and treats a Redis failure as allowed. A {@code LinkageError} (Bucket4j calling a Lettuce
     * method the runtime version no longer has) is treated the same way but logged as an error: it is a build
     * problem that keeps rate limiting off until fixed, and must not turn every sign-in into a {@code 500}.
     *
     * @param check the check; {@code true} means the request may go ahead
     * @return the check's answer, or {@code true} when Redis failed
     */
    private static boolean allowedUnlessRedisFails(BooleanSupplier check) {
        try {
            return check.getAsBoolean();
        } catch (RedisException | BucketExecutionException e) {
            log.warn("Rate limit check skipped, Redis is unavailable: {}", e.toString());
            return true;
        } catch (LinkageError e) {
            log.error("Rate limit check skipped, Bucket4j and Lettuce versions are incompatible: {}", e.toString());
            return true;
        }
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
     * Returns the error for a refused request: the same for a busy IP and a locked email.
     *
     * @return the exception to throw
     */
    private static CrateoException tooManyAttempts() {
        return new CrateoException(CommonErrorCode.RATE_LIMITED, DETAIL_TOO_MANY_ATTEMPTS);
    }
}
