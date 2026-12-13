package com.crateo.auth.core.config;

import static com.crateo.auth.core.constant.AuthConstants.AUTH_PROPERTIES_PREFIX;
import static com.crateo.auth.core.constant.AuthWebConstants.DEFAULT_REFRESH_COOKIE_NAME;
import static com.crateo.auth.core.constant.AuthWebConstants.DEFAULT_REFRESH_COOKIE_PATH;
import static com.crateo.auth.core.constant.AuthWebConstants.DEFAULT_REFRESH_COOKIE_SECURE;
import static com.crateo.auth.core.constant.CleanupConstants.DEFAULT_CLEANUP_CRON;
import static com.crateo.auth.core.constant.CleanupConstants.DEFAULT_CLEANUP_ZONE;
import static com.crateo.auth.core.constant.CleanupConstants.DEFAULT_SIGN_UP_RETENTION;
import static com.crateo.auth.core.constant.CleanupConstants.MIN_SIGN_UP_RETENTION_DAYS;
import static com.crateo.auth.core.constant.password.PasswordConstants.DEFAULT_PASSWORD_ITERATIONS;
import static com.crateo.auth.core.constant.password.PasswordConstants.DEFAULT_PASSWORD_MAX_CONCURRENT;
import static com.crateo.auth.core.constant.password.PasswordConstants.DEFAULT_PASSWORD_MAX_WAIT;
import static com.crateo.auth.core.constant.password.PasswordConstants.DEFAULT_PASSWORD_MEMORY_KIB;
import static com.crateo.auth.core.constant.password.PasswordConstants.DEFAULT_PASSWORD_PARALLELISM;
import static com.crateo.auth.core.constant.password.PasswordConstants.MIN_PASSWORD_ITERATIONS;
import static com.crateo.auth.core.constant.password.PasswordConstants.MIN_PASSWORD_MAX_CONCURRENT;
import static com.crateo.auth.core.constant.password.PasswordConstants.MIN_PASSWORD_MEMORY_KIB;
import static com.crateo.auth.core.constant.password.PasswordConstants.MIN_PASSWORD_PARALLELISM;
import static com.crateo.auth.core.constant.security.AuditConstants.DEFAULT_AUDIT_IP_RETENTION;
import static com.crateo.auth.core.constant.security.AuditConstants.MIN_AUDIT_IP_RETENTION_DAYS;
import static com.crateo.auth.core.constant.security.RateLimitConstants.DEFAULT_INVITE_CAPACITY;
import static com.crateo.auth.core.constant.security.RateLimitConstants.DEFAULT_INVITE_REFILL_PERIOD;
import static com.crateo.auth.core.constant.security.RateLimitConstants.DEFAULT_IP_CAPACITY;
import static com.crateo.auth.core.constant.security.RateLimitConstants.DEFAULT_IP_REFILL_PERIOD;
import static com.crateo.auth.core.constant.security.RateLimitConstants.DEFAULT_LOCKOUT;
import static com.crateo.auth.core.constant.security.RateLimitConstants.DEFAULT_MAX_FAILURES;
import static com.crateo.auth.core.constant.security.RateLimitConstants.DEFAULT_RATE_LIMIT_REDIS_TIMEOUT;
import static com.crateo.auth.core.constant.security.RateLimitConstants.MIN_INVITE_CAPACITY;
import static com.crateo.auth.core.constant.security.RateLimitConstants.MIN_IP_CAPACITY;
import static com.crateo.auth.core.constant.security.RateLimitConstants.MIN_MAX_FAILURES;
import static com.crateo.auth.core.constant.security.RateLimitConstants.MIN_RATE_LIMIT_PERIOD_SECONDS;
import static com.crateo.auth.core.constant.security.RateLimitConstants.MIN_RATE_LIMIT_REDIS_TIMEOUT_MILLIS;
import static com.crateo.auth.core.constant.session.TokenConstants.DEFAULT_ACCESS_TOKEN_TTL;
import static com.crateo.auth.core.constant.session.TokenConstants.DEFAULT_EPHEMERAL_KEY;
import static com.crateo.auth.core.constant.session.TokenConstants.DEFAULT_REFRESH_AUDIENCE;
import static com.crateo.auth.core.constant.session.TokenConstants.DEFAULT_REFRESH_REUSE_GRACE;
import static com.crateo.auth.core.constant.session.TokenConstants.DEFAULT_REFRESH_TOKEN_TTL;
import static com.crateo.auth.core.constant.session.TokenConstants.DEFAULT_SELECTION_AUDIENCE;
import static com.crateo.auth.core.constant.session.TokenConstants.DEFAULT_SELECTION_TOKEN_TTL;
import static com.crateo.auth.core.constant.session.TokenConstants.MIN_TOKEN_TTL_SECONDS;
import static com.crateo.auth.core.constant.session.TokenConstants.SIGNING_KEY_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.DEFAULT_RESEND_COOLDOWN;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.MIN_RESEND_COOLDOWN_SECONDS;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.SIGN_IN_URL_REGEX;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_EXECUTOR_AWAIT_TERMINATION;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_EXECUTOR_CORE_POOL_SIZE;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_EXECUTOR_MAX_POOL_SIZE;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_EXECUTOR_QUEUE_CAPACITY;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_LEASE;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_RECOVERY_BATCH_SIZE;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_RECOVERY_CRON;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_RECOVERY_MAX_BATCHES;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_RETRY_DELAY_1;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_RETRY_DELAY_2;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_RETRY_DELAY_3;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_RETRY_DELAY_4;
import static com.crateo.auth.core.constant.signup.SignUpConstants.FIRST_ATTEMPT;
import static com.crateo.auth.core.constant.signup.SignUpConstants.MAX_SIGN_UP_RECOVERY_BATCH_SIZE;
import static com.crateo.auth.core.constant.signup.SignUpConstants.MIN_SIGN_UP_EXECUTOR_QUEUE_CAPACITY;
import static com.crateo.auth.core.constant.signup.SignUpConstants.MIN_SIGN_UP_EXECUTOR_THREADS;
import static com.crateo.auth.core.constant.signup.SignUpConstants.MIN_SIGN_UP_LEASE_SECONDS;
import static com.crateo.auth.core.constant.signup.SignUpConstants.MIN_SIGN_UP_RECOVERY_BATCH_SIZE;
import static com.crateo.auth.core.constant.signup.SignUpConstants.MIN_SIGN_UP_RECOVERY_MAX_BATCHES;
import static com.crateo.auth.core.constant.signup.SignUpConstants.MIN_SIGN_UP_RETRY_DELAY_SECONDS;
import static com.crateo.auth.core.constant.user.UserConstants.DEFAULT_ACCESS_CACHE_ENABLED;
import static com.crateo.auth.core.constant.user.UserConstants.DEFAULT_ACCESS_CACHE_TIMEOUT;
import static com.crateo.auth.core.constant.user.UserConstants.DEFAULT_ACCESS_CACHE_TTL;
import static com.crateo.platform.core.cache.CacheConstants.MIN_CACHE_TIMEOUT_MILLIS;
import static com.crateo.platform.core.cache.CacheConstants.MIN_CACHE_TTL_SECONDS;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_BATCH_SIZE;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_MAX_BATCHES;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_ZONE;
import static com.crateo.platform.core.retention.RetentionConstants.MAX_RETENTION_BATCH_SIZE;
import static com.crateo.platform.core.retention.RetentionConstants.MIN_RETENTION_BATCH_SIZE;
import static com.crateo.platform.core.retention.RetentionConstants.MIN_RETENTION_MAX_BATCHES;

import com.crateo.platform.core.job.ValidCron;
import com.crateo.platform.core.retention.CleanupSettings;
import com.crateo.platform.core.retention.RetentionProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Duration;
import java.util.List;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The auth module's settings, bound from {@code crateo.auth} and validated at startup, so a bad value stops the app
 * instead of weakening sign-in.
 *
 * @param tokens            token lifetimes, issuer and audiences
 * @param keys              the RSA keys that sign tokens
 * @param password          Argon2id parameters and the cap on concurrent hashing
 * @param rateLimit         sign-in and refresh limits per IP, and the lockout per email
 * @param refreshCookie     the cookie that carries the web app's refresh token
 * @param cleanup           the nightly job that deletes expired refresh tokens and clears old client IPs
 * @param accessCache       the Redis cache of each user's access
 * @param signUpSaga        how a sign-up's saga runs after commit, is retried, and is recovered by its job
 * @param emailVerification how often a new verification link may be sent, and the pool that sends it
 * @param audit             the pool that writes security audit entries
 */
@Validated
@ConfigurationProperties(prefix = AUTH_PROPERTIES_PREFIX)
public record AuthProperties(
        @Valid @NotNull Tokens tokens,
        @DefaultValue @Valid @NotNull Keys keys,
        @DefaultValue @Valid @NotNull Password password,
        @DefaultValue @Valid @NotNull RateLimit rateLimit,
        @DefaultValue @Valid @NotNull RefreshCookie refreshCookie,
        @DefaultValue @Valid @NotNull Cleanup cleanup,
        @DefaultValue @Valid @NotNull AccessCache accessCache,
        @DefaultValue @Valid @NotNull SignUpSaga signUpSaga,
        @DefaultValue @Valid @NotNull EmailVerification emailVerification,
        @DefaultValue @Valid @NotNull Audit audit
) {

    /**
     * Background security audit writes.
     *
     * @param executor the pool that writes them
     */
    public record Audit(@DefaultValue @Valid @NotNull Executor executor) {
    }

    /**
     * Emails about an account's address: verification links (the first by the sign-up's saga, later ones when asked
     * for, after an unverified user signs in, or when someone signs up with the address again) and, for a verified
     * address, an "account exists" email linking to sign-in.
     *
     * @param resendCooldown the least time between two such emails to one address; the sign-up's first email restarts
     *                       it, and every later one (the form, a sign-in, a repeated sign-up) waits for it, so nothing
     *                       can flood an inbox
     * @param executor       the pool that sends them, apart from the sign-up pool so a burst never delays a sign-up
     * @param signInUrl      the web app's sign-in page, linked from the "account exists" email; an absolute http(s)
     *                       URL. No default: it must be set in {@code application.yml}, or startup fails
     */
    public record EmailVerification(
            @DefaultValue(DEFAULT_RESEND_COOLDOWN) @NotNull @DurationMin(seconds = MIN_RESEND_COOLDOWN_SECONDS)
            Duration resendCooldown,
            @DefaultValue @Valid @NotNull Executor executor,
            @NotBlank @Pattern(regexp = SIGN_IN_URL_REGEX) String signInUrl
    ) {
    }

    /**
     * How a sign-up's saga runs: on {@code executor} right after the sign-up commits, then by {@code recovery} for any
     * run that failed, was rejected by a full executor, or was lost when an instance stopped.
     *
     * @param lease       how long a claimed sign-up stays reserved for its run; another run may claim it after that
     * @param retryDelays the waits before each retry; a sign-up is run once, then once more after each wait, then
     *                    marked {@code FAILED}
     * @param executor    the after-commit pool
     * @param recovery    the job that runs every due sign-up
     */
    public record SignUpSaga(
            @DefaultValue(DEFAULT_SIGN_UP_LEASE) @NotNull @DurationMin(seconds = MIN_SIGN_UP_LEASE_SECONDS)
            Duration lease,
            @DefaultValue({DEFAULT_SIGN_UP_RETRY_DELAY_1, DEFAULT_SIGN_UP_RETRY_DELAY_2, DEFAULT_SIGN_UP_RETRY_DELAY_3,
                    DEFAULT_SIGN_UP_RETRY_DELAY_4})
            @NotEmpty List<@NotNull @DurationMin(seconds = MIN_SIGN_UP_RETRY_DELAY_SECONDS) Duration> retryDelays,
            @DefaultValue @Valid @NotNull Executor executor,
            @DefaultValue @Valid @NotNull Recovery recovery
    ) {

        /**
         * Returns how many runs a sign-up gets in all: once, then once per retry delay.
         *
         * @return {@code retryDelays} size plus one
         */
        public int maxAttempts() {
            return retryDelays.size() + FIRST_ATTEMPT;
        }
    }

    /**
     * A bounded pool for work that runs after the request answers: each sign-up's saga
     * ({@code sign-up-saga.executor}), a new verification link ({@code email-verification.executor}), or an audit
     * entry ({@code audit.executor}). All take the same defaults.
     *
     * @param corePoolSize     threads kept alive
     * @param maxPoolSize      threads at most, once the queue is full
     * @param queueCapacity    tasks waiting for a thread; past it, a saga waits for the recovery job, a link for the
     *                         user to ask again, and an audit entry is written on the caller's thread
     * @param awaitTermination how long shutdown waits for queued tasks; the recovery job runs any saga left over
     */
    public record Executor(
            @DefaultValue(DEFAULT_SIGN_UP_EXECUTOR_CORE_POOL_SIZE) @Min(MIN_SIGN_UP_EXECUTOR_THREADS) int corePoolSize,
            @DefaultValue(DEFAULT_SIGN_UP_EXECUTOR_MAX_POOL_SIZE) @Min(MIN_SIGN_UP_EXECUTOR_THREADS) int maxPoolSize,
            @DefaultValue(DEFAULT_SIGN_UP_EXECUTOR_QUEUE_CAPACITY) @Min(MIN_SIGN_UP_EXECUTOR_QUEUE_CAPACITY)
            int queueCapacity,
            @DefaultValue(DEFAULT_SIGN_UP_EXECUTOR_AWAIT_TERMINATION) @NotNull @DurationMin Duration awaitTermination
    ) {
    }

    /**
     * The job that runs every due sign-up: retries after a failure, and sagas the executor rejected, or lost when an
     * instance stopped.
     *
     * @param cron             when it runs, seconds first
     * @param zone             the time zone {@code cron} is read in
     * @param batchSize        sign-ups read per batch
     * @param maxBatchesPerRun batches per run; whatever is left waits for the next run
     * @param lock             the Redis lock that lets one instance run it at a time
     */
    public record Recovery(
            @DefaultValue(DEFAULT_SIGN_UP_RECOVERY_CRON) @NotBlank @ValidCron String cron,
            @DefaultValue(DEFAULT_RETENTION_ZONE) @NotBlank String zone,
            @DefaultValue(DEFAULT_SIGN_UP_RECOVERY_BATCH_SIZE) @Min(MIN_SIGN_UP_RECOVERY_BATCH_SIZE)
            @Max(MAX_SIGN_UP_RECOVERY_BATCH_SIZE) int batchSize,
            @DefaultValue(DEFAULT_SIGN_UP_RECOVERY_MAX_BATCHES) @Min(MIN_SIGN_UP_RECOVERY_MAX_BATCHES)
            int maxBatchesPerRun,
            @DefaultValue @Valid @NotNull RetentionProperties.Lock lock
    ) {
    }

    /**
     * The Redis cache of each user's access ({@code MembershipService.activeAccess}).
     *
     * @param enabled {@code false} reads MySQL on every call; invalidation still runs, so other instances stay right
     * @param ttl     how long an entry lives; every access change invalidates it, so this only bounds a lost
     *                invalidation
     * @param timeout how long one cache call waits for Redis before the read goes to MySQL instead
     */
    public record AccessCache(
            @DefaultValue(DEFAULT_ACCESS_CACHE_ENABLED) boolean enabled,
            @DefaultValue(DEFAULT_ACCESS_CACHE_TTL) @NotNull @DurationMin(seconds = MIN_CACHE_TTL_SECONDS) Duration ttl,
            @DefaultValue(DEFAULT_ACCESS_CACHE_TIMEOUT) @NotNull @DurationMin(millis = MIN_CACHE_TIMEOUT_MILLIS)
            Duration timeout
    ) {
    }

    /**
     * Token lifetimes, issuer and audiences.
     *
     * @param issuer            the {@code iss} claim; must equal {@code crateo.security.jwt.issuer}, which checks it
     * @param audience          the access token's {@code aud}; must equal {@code crateo.security.jwt.audience}
     * @param accessTtl         access token lifetime (design doc §8: 15 minutes)
     * @param refreshTtl        refresh token lifetime, renewed on every rotation (design doc §8: 30 days)
     * @param selectionTtl      how long a user with several businesses has to choose one
     * @param refreshReuseGrace a token reused this soon after rotation is treated as a client retry: refused, but its
     *                          family is kept
     * @param selectionAudience the selection token's {@code aud}; must differ from {@code audience}
     * @param refreshAudience   the refresh token's {@code aud}; must differ from {@code audience} and
     *                          {@code selectionAudience}
     */
    public record Tokens(
            @NotBlank String issuer,
            @NotBlank String audience,
            @DefaultValue(DEFAULT_ACCESS_TOKEN_TTL) @NotNull @DurationMin(seconds = MIN_TOKEN_TTL_SECONDS)
            Duration accessTtl,
            @DefaultValue(DEFAULT_REFRESH_TOKEN_TTL) @NotNull @DurationMin(seconds = MIN_TOKEN_TTL_SECONDS)
            Duration refreshTtl,
            @DefaultValue(DEFAULT_SELECTION_TOKEN_TTL) @NotNull @DurationMin(seconds = MIN_TOKEN_TTL_SECONDS)
            Duration selectionTtl,
            @DefaultValue(DEFAULT_REFRESH_REUSE_GRACE) @NotNull @DurationMin Duration refreshReuseGrace,
            @DefaultValue(DEFAULT_SELECTION_AUDIENCE) @NotBlank String selectionAudience,
            @DefaultValue(DEFAULT_REFRESH_AUDIENCE) @NotBlank String refreshAudience
    ) {
    }

    /**
     * The RSA keys that sign tokens.
     *
     * @param signing   PKCS#8 PEM private keys; the first signs, all are published in the JWKS so tokens signed by a
     *                  key being retired stay valid; keep a retired key for the refresh-token lifetime. From the
     *                  environment, e.g. {@code CRATEO_AUTH_KEYS_SIGNING_0_ID} and
     *                  {@code CRATEO_AUTH_KEYS_SIGNING_0_PRIVATEKEY}; never from the repository
     * @param ephemeral when no key is configured, generate one in memory at startup; for local runs and tests only,
     *                  because every instance would sign with a different key
     */
    public record Keys(
            @DefaultValue @NotNull List<@Valid @NotNull SigningKey> signing,
            @DefaultValue(DEFAULT_EPHEMERAL_KEY) boolean ephemeral
    ) {
    }

    /**
     * One RSA signing key.
     *
     * @param id         the {@code kid}, unique among the configured keys
     * @param privateKey the PKCS#8 PEM private key ({@code -----BEGIN PRIVATE KEY-----})
     */
    public record SigningKey(@NotBlank String id, @NotBlank String privateKey) {

        /**
         * Describes the key without its private part, so the key never reaches a log.
         *
         * @return the key ID only
         */
        @Override
        public String toString() {
            return String.format(SIGNING_KEY_TO_STRING_FORMAT, id);
        }
    }

    /**
     * Argon2id parameters and the cap on concurrent hashing.
     *
     * @param memoryKib     memory per hash in KiB
     * @param iterations    passes over that memory
     * @param parallelism   lanes per hash
     * @param maxConcurrent hashes running at once; zero means one per CPU core
     * @param maxWait       how long a sign-in waits for a hashing slot before it gets {@code AUTH_SIGN_IN_BUSY}
     */
    public record Password(
            @DefaultValue(DEFAULT_PASSWORD_MEMORY_KIB) @Min(MIN_PASSWORD_MEMORY_KIB) int memoryKib,
            @DefaultValue(DEFAULT_PASSWORD_ITERATIONS) @Min(MIN_PASSWORD_ITERATIONS) int iterations,
            @DefaultValue(DEFAULT_PASSWORD_PARALLELISM) @Min(MIN_PASSWORD_PARALLELISM) int parallelism,
            @DefaultValue(DEFAULT_PASSWORD_MAX_CONCURRENT) @Min(MIN_PASSWORD_MAX_CONCURRENT) int maxConcurrent,
            @DefaultValue(DEFAULT_PASSWORD_MAX_WAIT) @NotNull @DurationMin Duration maxWait
    ) {
    }

    /**
     * Limits per IP, the lockout per email, and the invite limit per business.
     *
     * @param ipCapacity      requests one IP may make in a burst, per scope
     * @param ipRefillPeriod  time for an empty IP bucket to refill completely
     * @param maxFailures     failed sign-ins per email before it is locked
     * @param lockout         time for a locked email to regain all {@code maxFailures} attempts; one comes back every
     *                        {@code lockout / maxFailures}
     * @param redisTimeout    how long one check waits for Redis before the request goes ahead without it
     * @param inviteCapacity  invites one business may send in a burst
     * @param inviteRefill    time for a business's empty invite bucket to refill completely
     */
    public record RateLimit(
            @DefaultValue(DEFAULT_IP_CAPACITY) @Min(MIN_IP_CAPACITY) int ipCapacity,
            @DefaultValue(DEFAULT_IP_REFILL_PERIOD) @NotNull @DurationMin(seconds = MIN_RATE_LIMIT_PERIOD_SECONDS)
            Duration ipRefillPeriod,
            @DefaultValue(DEFAULT_MAX_FAILURES) @Min(MIN_MAX_FAILURES) int maxFailures,
            @DefaultValue(DEFAULT_LOCKOUT) @NotNull @DurationMin(seconds = MIN_RATE_LIMIT_PERIOD_SECONDS)
            Duration lockout,
            @DefaultValue(DEFAULT_RATE_LIMIT_REDIS_TIMEOUT) @NotNull
            @DurationMin(millis = MIN_RATE_LIMIT_REDIS_TIMEOUT_MILLIS) Duration redisTimeout,
            @DefaultValue(DEFAULT_INVITE_CAPACITY) @Min(MIN_INVITE_CAPACITY) int inviteCapacity,
            @DefaultValue(DEFAULT_INVITE_REFILL_PERIOD) @NotNull
            @DurationMin(seconds = MIN_RATE_LIMIT_PERIOD_SECONDS) Duration inviteRefill
    ) {
    }

    /**
     * The cookie that carries the web app's refresh token: {@code HttpOnly}, {@code SameSite=Strict}, sent only to the
     * public auth routes.
     *
     * @param name   the cookie name
     * @param path   the path the browser sends it to; covers refresh and sign-out
     * @param secure send it over HTTPS only; turn off only for local HTTP runs in a browser that needs it
     */
    public record RefreshCookie(
            @DefaultValue(DEFAULT_REFRESH_COOKIE_NAME) @NotBlank String name,
            @DefaultValue(DEFAULT_REFRESH_COOKIE_PATH) @NotBlank String path,
            @DefaultValue(DEFAULT_REFRESH_COOKIE_SECURE) boolean secure
    ) {
    }

    /**
     * The nightly job that deletes expired refresh tokens, clears old client IPs and deletes old completed sign-ups.
     *
     * @param cron              when it runs
     * @param zone              the time zone of {@code cron}
     * @param auditIpRetention  how long a client IP stays in {@code security_audit_event}
     * @param signUpRetention   how long a {@code COMPLETED} row stays in {@code sign_up}; {@code FAILED} and open rows
     *                          are never deleted
     * @param batchSize         rows per statement, so one statement never holds its locks for long
     * @param maxBatchesPerRun  statements per table per run; whatever is left waits for the next run
     * @param lock              the job lock's TTL and retries, as for the retention job
     */
    public record Cleanup(
            @DefaultValue(DEFAULT_CLEANUP_CRON) @NotBlank @ValidCron String cron,
            @DefaultValue(DEFAULT_CLEANUP_ZONE) @NotBlank String zone,
            @DefaultValue(DEFAULT_AUDIT_IP_RETENTION) @NotNull @DurationMin(days = MIN_AUDIT_IP_RETENTION_DAYS)
            Duration auditIpRetention,
            @DefaultValue(DEFAULT_SIGN_UP_RETENTION) @NotNull @DurationMin(days = MIN_SIGN_UP_RETENTION_DAYS)
            Duration signUpRetention,
            @DefaultValue(DEFAULT_RETENTION_BATCH_SIZE) @Min(MIN_RETENTION_BATCH_SIZE) @Max(MAX_RETENTION_BATCH_SIZE)
            int batchSize,
            @DefaultValue(DEFAULT_RETENTION_MAX_BATCHES) @Min(MIN_RETENTION_MAX_BATCHES) int maxBatchesPerRun,
            @DefaultValue @Valid @NotNull RetentionProperties.Lock lock
    ) implements CleanupSettings {
    }
}
