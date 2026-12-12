package com.crateo.verification.core.config;

import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_BATCH_SIZE;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_MAX_BATCHES;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_ZONE;
import static com.crateo.platform.core.retention.RetentionConstants.MAX_RETENTION_BATCH_SIZE;
import static com.crateo.platform.core.retention.RetentionConstants.MIN_RETENTION_BATCH_SIZE;
import static com.crateo.platform.core.retention.RetentionConstants.MIN_RETENTION_DAYS;
import static com.crateo.platform.core.retention.RetentionConstants.MIN_RETENTION_MAX_BATCHES;
import static com.crateo.verification.core.constant.ChallengeConstants.DEFAULT_CHALLENGE_RETENTION;
import static com.crateo.verification.core.constant.ChallengeConstants.DEFAULT_EMAIL_VERIFICATION_TTL;
import static com.crateo.verification.core.constant.ChallengeConstants.DEFAULT_INVITE_TTL;
import static com.crateo.verification.core.constant.ChallengeConstants.DEFAULT_PASSWORD_RESET_TTL;
import static com.crateo.verification.core.constant.ChallengeConstants.DEFAULT_VERIFICATION_CLEANUP_CRON;
import static com.crateo.verification.core.constant.ChallengeConstants.LINK_BASE_URL_REGEX;
import static com.crateo.verification.core.constant.ChallengeConstants.MIN_TOKEN_TTL_MINUTES;
import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_PROPERTIES_PREFIX;

import com.crateo.platform.core.job.ValidCron;
import com.crateo.platform.core.retention.CleanupSettings;
import com.crateo.platform.core.retention.RetentionProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The verification module's settings, bound from {@code crateo.verification} and validated at startup, so a bad value
 * stops the app instead of failing later.
 *
 * @param emailVerification the email-verification link
 * @param passwordReset     the password-reset link
 * @param invite            the invite link
 * @param cleanup           the nightly job that deletes long-expired challenges
 */
@Validated
@ConfigurationProperties(prefix = VERIFICATION_PROPERTIES_PREFIX)
public record VerificationProperties(
        @DefaultValue @Valid @NotNull EmailVerification emailVerification,
        @DefaultValue @Valid @NotNull PasswordReset passwordReset,
        @DefaultValue @Valid @NotNull Invite invite,
        @DefaultValue @Valid @NotNull Cleanup cleanup
) {

    /**
     * The email-verification link.
     *
     * @param url the web app's page that reads the token from the link's fragment and submits it; an absolute
     *            http(s) URL without a fragment. No default: it must be set in {@code application.yml}, or startup
     *            fails
     * @param ttl how long a link works
     */
    public record EmailVerification(
            @NotBlank @Pattern(regexp = LINK_BASE_URL_REGEX) String url,
            @DefaultValue(DEFAULT_EMAIL_VERIFICATION_TTL) @NotNull @DurationMin(minutes = MIN_TOKEN_TTL_MINUTES)
            Duration ttl
    ) {
    }

    /**
     * The password-reset link.
     *
     * @param url the web app's page that reads the token from the link's fragment and asks for the new password; an
     *            absolute http(s) URL without a fragment. No default: it must be set in {@code application.yml}, or
     *            startup fails
     * @param ttl how long a link works
     */
    public record PasswordReset(
            @NotBlank @Pattern(regexp = LINK_BASE_URL_REGEX) String url,
            @DefaultValue(DEFAULT_PASSWORD_RESET_TTL) @NotNull @DurationMin(minutes = MIN_TOKEN_TTL_MINUTES)
            Duration ttl
    ) {
    }

    /**
     * The invite link.
     *
     * @param url the web app's page that reads the token from the link's fragment and accepts the invite; an absolute
     *            http(s) URL without a fragment. No default: it must be set in {@code application.yml}, or startup
     *            fails
     * @param ttl how long a link works
     */
    public record Invite(
            @NotBlank @Pattern(regexp = LINK_BASE_URL_REGEX) String url,
            @DefaultValue(DEFAULT_INVITE_TTL) @NotNull @DurationMin(minutes = MIN_TOKEN_TTL_MINUTES) Duration ttl
    ) {
    }

    /**
     * The nightly job that deletes challenges once they have been expired for {@code retention}.
     *
     * @param cron             when it runs, seconds first
     * @param zone             the time zone {@code cron} is read in
     * @param retention        how long a challenge is kept after it expires
     * @param batchSize        rows per statement, so one statement never holds its locks for long
     * @param maxBatchesPerRun statements per run; whatever is left waits for the next run
     * @param lock             the Redis lock that lets one instance run it at a time
     */
    public record Cleanup(
            @DefaultValue(DEFAULT_VERIFICATION_CLEANUP_CRON) @NotBlank @ValidCron String cron,
            @DefaultValue(DEFAULT_RETENTION_ZONE) @NotBlank String zone,
            @DefaultValue(DEFAULT_CHALLENGE_RETENTION) @NotNull @DurationMin(days = MIN_RETENTION_DAYS)
            Duration retention,
            @DefaultValue(DEFAULT_RETENTION_BATCH_SIZE) @Min(MIN_RETENTION_BATCH_SIZE) @Max(MAX_RETENTION_BATCH_SIZE)
            int batchSize,
            @DefaultValue(DEFAULT_RETENTION_MAX_BATCHES) @Min(MIN_RETENTION_MAX_BATCHES) int maxBatchesPerRun,
            @DefaultValue @Valid @NotNull RetentionProperties.Lock lock
    ) implements CleanupSettings {
    }
}
