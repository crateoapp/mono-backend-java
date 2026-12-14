package com.crateo.storage.core.config;

import static com.crateo.storage.core.StorageTestFixtures.BLANK;
import static com.crateo.storage.core.StorageTestFixtures.BUCKET;
import static com.crateo.storage.core.StorageTestFixtures.BUCKET_PROPERTY;
import static com.crateo.storage.core.StorageTestFixtures.EMULATOR_ENDPOINT;
import static com.crateo.storage.core.StorageTestFixtures.ENDPOINT_PROPERTY;
import static com.crateo.storage.core.StorageTestFixtures.PRESIGN_TTL_PROPERTY;
import static com.crateo.storage.core.StorageTestFixtures.REGION;
import static com.crateo.storage.core.StorageTestFixtures.REGION_PROPERTY;
import static com.crateo.storage.core.StorageTestFixtures.properties;
import static com.crateo.storage.core.StorageTestFixtures.property;
import static com.crateo.storage.core.constant.StorageConstants.AWS_PUBLIC_BASE_URL_FORMAT;
import static com.crateo.storage.core.constant.StorageConstants.DEFAULT_PRESIGN_TTL;
import static com.crateo.storage.core.constant.StorageConstants.EMULATOR_PUBLIC_BASE_URL_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * Tests {@code StorageProperties} as {@code StorageConfiguration} binds it: required settings, the link lifetime's
 * bounds and default, the emulator switch, where public files are served from, and the S3 beans built in both modes.
 */
class StoragePropertiesTest {

    private static final String CDN_URL = "https://files.crateo.example";
    private static final String TRAILING_SLASH = "/";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(StorageConfiguration.class);

    /**
     * Verifies the bucket and region bind, the link lifetime defaults to {@code DEFAULT_PRESIGN_TTL}, and the S3
     * client and presigner are built for AWS.
     */
    @Test
    void bindsWithDefaults() {
        runner.withPropertyValues(property(BUCKET_PROPERTY, BUCKET), property(REGION_PROPERTY, REGION))
                .run(context -> {
                    StorageProperties.S3 s3 = context.getBean(StorageProperties.class).s3();
                    assertThat(s3.bucket()).isEqualTo(BUCKET);
                    assertThat(s3.region()).isEqualTo(REGION);
                    assertThat(s3.presignTtl()).isEqualTo(DurationStyle.detectAndParse(DEFAULT_PRESIGN_TTL));
                    assertThat(s3.emulatorEndpoint()).isEmpty();
                    assertThat(context).hasSingleBean(S3Client.class).hasSingleBean(S3Presigner.class);
                });
    }

    /**
     * Verifies the S3 client and presigner are built for an emulator when an endpoint is set.
     */
    @Test
    void buildsClientsForAnEmulator() {
        runner.withPropertyValues(property(BUCKET_PROPERTY, BUCKET), property(REGION_PROPERTY, REGION),
                property(ENDPOINT_PROPERTY, EMULATOR_ENDPOINT)).run(context -> {
                    assertThat(context.getBean(StorageProperties.class).s3().emulatorEndpoint())
                            .contains(URI.create(EMULATOR_ENDPOINT));
                    assertThat(context).hasSingleBean(S3Client.class).hasSingleBean(S3Presigner.class);
                });
    }

    /**
     * Verifies startup fails without a bucket or a region.
     */
    @Test
    void requiresBucketAndRegion() {
        runner.withPropertyValues(property(REGION_PROPERTY, REGION)).run(context -> assertThat(context).hasFailed());
        runner.withPropertyValues(property(BUCKET_PROPERTY, BUCKET)).run(context -> assertThat(context).hasFailed());
    }

    /**
     * Verifies startup fails for a link lifetime under a minute or over the seven days SigV4 allows.
     *
     * @param presignTtl the lifetime
     */
    @ParameterizedTest
    @ValueSource(strings = {"59s", "8d"})
    void refusesLinkLifetimesOutOfBounds(String presignTtl) {
        runner.withPropertyValues(property(BUCKET_PROPERTY, BUCKET), property(REGION_PROPERTY, REGION),
                property(PRESIGN_TTL_PROPERTY, presignTtl)).run(context -> assertThat(context).hasFailed());
    }

    /**
     * Verifies startup accepts a link lifetime of exactly one minute and exactly seven days.
     *
     * @param presignTtl the lifetime
     */
    @ParameterizedTest
    @ValueSource(strings = {"1m", "7d"})
    void acceptsLinkLifetimesAtTheBounds(String presignTtl) {
        runner.withPropertyValues(property(BUCKET_PROPERTY, BUCKET), property(REGION_PROPERTY, REGION),
                property(PRESIGN_TTL_PROPERTY, presignTtl)).run(context -> assertThat(context).hasNotFailed());
    }

    /**
     * Verifies a blank endpoint means AWS, and a set one is trimmed.
     */
    @Test
    void readsTheEmulatorEndpoint() {
        assertThat(properties(null, null).s3().emulatorEndpoint()).isEmpty();
        assertThat(properties(BLANK, null).s3().emulatorEndpoint()).isEmpty();
        assertThat(properties(BLANK + EMULATOR_ENDPOINT + BLANK, null).s3().emulatorEndpoint())
                .contains(URI.create(EMULATOR_ENDPOINT));
    }

    /**
     * Verifies public files are served from the bucket's AWS URL by default, and from the emulator's path-style
     * bucket URL, without a doubled slash, when an endpoint is set.
     */
    @Test
    void derivesThePublicUrlBase() {
        String emulatorBase = String.format(EMULATOR_PUBLIC_BASE_URL_FORMAT, EMULATOR_ENDPOINT, BUCKET);

        assertThat(properties(null, null).s3().publicUrlBase())
                .isEqualTo(String.format(AWS_PUBLIC_BASE_URL_FORMAT, BUCKET, REGION));
        assertThat(properties(EMULATOR_ENDPOINT, BLANK).s3().publicUrlBase()).isEqualTo(emulatorBase);
        assertThat(properties(EMULATOR_ENDPOINT + TRAILING_SLASH, null).s3().publicUrlBase()).isEqualTo(emulatorBase);
    }

    /**
     * Verifies a set {@code publicBaseUrl} wins over both, trimmed and without its trailing slash.
     */
    @Test
    void prefersTheConfiguredPublicBaseUrl() {
        assertThat(properties(EMULATOR_ENDPOINT, BLANK + CDN_URL + TRAILING_SLASH + BLANK).s3().publicUrlBase())
                .isEqualTo(CDN_URL);
        assertThat(properties(null, CDN_URL).s3().publicUrlBase()).isEqualTo(CDN_URL);
    }
}
