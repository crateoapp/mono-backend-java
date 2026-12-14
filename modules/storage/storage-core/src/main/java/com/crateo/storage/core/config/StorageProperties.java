package com.crateo.storage.core.config;

import static com.crateo.storage.core.constant.StorageConstants.AWS_PUBLIC_BASE_URL_FORMAT;
import static com.crateo.storage.core.constant.StorageConstants.DEFAULT_PRESIGN_TTL;
import static com.crateo.storage.core.constant.StorageConstants.EMULATOR_PUBLIC_BASE_URL_FORMAT;
import static com.crateo.storage.core.constant.StorageConstants.MAX_PRESIGN_TTL_DAYS;
import static com.crateo.storage.core.constant.StorageConstants.MIN_PRESIGN_TTL_MINUTES;
import static com.crateo.storage.core.constant.StorageConstants.STORAGE_PROPERTIES_PREFIX;
import static com.crateo.storage.core.constant.StorageConstants.URL_PATH_SEPARATOR;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The storage module's settings, bound from {@code crateo.storage} and validated at startup.
 *
 * @param s3 the S3 bucket and how to reach it
 */
@Validated
@ConfigurationProperties(prefix = STORAGE_PROPERTIES_PREFIX)
public record StorageProperties(@Valid @NotNull S3 s3) {

    /**
     * The S3 bucket, how to reach it and where public files are served from. In AWS, credentials come from the
     * default chain (the ECS task role).
     *
     * @param bucket        the bucket holding every file; its policy allows anonymous reads of {@code public/} only
     * @param region        the bucket's AWS region
     * @param endpoint      a local S3 emulator's URL, e.g. {@code http://localhost:9090}; blank in AWS. When set, the
     *                      client uses path-style addressing and placeholder credentials
     * @param presignTtl    how long a signed download link works
     * @param publicBaseUrl where public files are served from, e.g. a CDN serving the bucket's keys at the same
     *                      paths; blank to use the bucket's own URL
     */
    public record S3(
            @NotBlank String bucket,
            @NotBlank String region,
            @Nullable String endpoint,
            @DefaultValue(DEFAULT_PRESIGN_TTL) @NotNull
            @DurationMin(minutes = MIN_PRESIGN_TTL_MINUTES) @DurationMax(days = MAX_PRESIGN_TTL_DAYS)
            Duration presignTtl,
            @Nullable String publicBaseUrl
    ) {

        /**
         * Returns the base URL of public files, without a trailing slash: {@code publicBaseUrl} when set, else the
         * emulator's path-style bucket URL, else the bucket's AWS URL.
         *
         * @return the base URL
         */
        public String publicUrlBase() {
            if (StringUtils.isNotBlank(publicBaseUrl)) {
                return StringUtils.stripEnd(publicBaseUrl.trim(), URL_PATH_SEPARATOR);
            }
            return emulatorEndpoint()
                    .map(uri -> String.format(EMULATOR_PUBLIC_BASE_URL_FORMAT,
                            StringUtils.stripEnd(uri.toString(), URL_PATH_SEPARATOR), bucket))
                    .orElseGet(() -> String.format(AWS_PUBLIC_BASE_URL_FORMAT, bucket, region));
        }

        /**
         * Returns the emulator's URL, or empty when the client talks to AWS.
         *
         * @return the emulator's URL, if one is set
         */
        public Optional<URI> emulatorEndpoint() {
            return StringUtils.isBlank(endpoint) ? Optional.empty() : Optional.of(URI.create(endpoint.trim()));
        }
    }
}
