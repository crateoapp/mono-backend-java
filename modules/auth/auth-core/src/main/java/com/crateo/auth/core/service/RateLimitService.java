package com.crateo.auth.core.service;

import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * The sign-in protections of design doc §8: a token bucket per IP and scope, and a lockout per email after repeated
 * failures. Both answer with the same {@code COMMON_RATE_LIMITED}, and an email with no account is counted like any
 * other, so a lockout never reveals whether an account exists.
 *
 * <p>Redis is never the source of truth: when it is down or slower than {@code crateo.auth.rate-limit.redis-timeout},
 * the request goes ahead without the check and a warning is logged. Sign-in stays available, but is unprotected from
 * brute force until Redis is back. The same happens, logged as an error, when the Bucket4j and Lettuce versions on
 * the classpath turn out to be incompatible.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface RateLimitService {

    /**
     * Takes one request from the bucket of {@code clientIp} for {@code scope}. An IPv6 address counts under its /64
     * network, so a client can't escape the limit by rotating addresses within its own network.
     *
     * @param scope    the endpoint group
     * @param clientIp the caller's IP address
     * @throws CrateoException with {@code COMMON_RATE_LIMITED} when the bucket is empty, or
     *                         {@code COMMON_VALIDATION_FAILED} when an argument is null or blank
     */
    void requireIpAllowed(@NotNull RateLimitScope scope, @NotBlank String clientIp);

    /**
     * Takes one sign-in attempt from {@code email}'s bucket, before the password is checked. Taking it is atomic
     * across every instance, so no more than {@code crateo.auth.rate-limit.max-failures} password checks for one
     * email can run per lockout period, however many requests arrive at once. A failed sign-in keeps the attempt
     * taken; a successful one calls {@code clearFailures}; one whose password could not be checked calls
     * {@code refundAttempt}.
     *
     * @param email the normalised address
     * @throws CrateoException with {@code COMMON_RATE_LIMITED} when the email has no attempts left, or
     *                         {@code COMMON_VALIDATION_FAILED} when {@code email} is blank
     */
    void reserveAttempt(@NotBlank String email);

    /**
     * Gives back an attempt taken by {@code reserveAttempt} when the password was never checked (no hashing slot
     * freed up in time), so a busy server never locks a user out. Never fills the bucket beyond its capacity.
     *
     * @param email the normalised address
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code email} is blank
     */
    void refundAttempt(@NotBlank String email);

    /**
     * Forgets {@code email}'s failures after a successful sign-in, so its bucket starts full again.
     *
     * @param email the normalised address
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code email} is blank
     */
    void clearFailures(@NotBlank String email);
}
