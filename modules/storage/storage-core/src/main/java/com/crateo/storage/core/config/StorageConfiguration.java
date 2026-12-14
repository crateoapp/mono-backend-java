package com.crateo.storage.core.config;

import static com.crateo.storage.core.constant.StorageConstants.EMULATOR_ACCESS_KEY_ID;
import static com.crateo.storage.core.constant.StorageConstants.EMULATOR_SECRET_ACCESS_KEY;

import java.net.URI;
import java.util.Optional;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * Wires StorageModule's settings and its S3 client and presigner: against AWS with the default credential chain, or
 * against a local emulator when {@code crateo.storage.s3.endpoint} is set. Spring closes both on shutdown.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(StorageProperties.class)
public class StorageConfiguration {

    /**
     * Creates the S3 client.
     *
     * @param properties the storage settings
     * @return the client
     */
    @Bean
    S3Client s3Client(StorageProperties properties) {
        StorageProperties.S3 s3 = properties.s3();
        Optional<URI> emulatorEndpoint = s3.emulatorEndpoint();
        S3ClientBuilder builder = S3Client.builder()
                .region(Region.of(s3.region()))
                .credentialsProvider(credentialsProvider(emulatorEndpoint.isPresent()))
                .forcePathStyle(emulatorEndpoint.isPresent());
        emulatorEndpoint.ifPresent(builder::endpointOverride);
        return builder.build();
    }

    /**
     * Creates the presigner that signs download links.
     *
     * @param properties the storage settings
     * @return the presigner
     */
    @Bean
    S3Presigner s3Presigner(StorageProperties properties) {
        StorageProperties.S3 s3 = properties.s3();
        Optional<URI> emulatorEndpoint = s3.emulatorEndpoint();
        S3Presigner.Builder builder = S3Presigner.builder()
                .region(Region.of(s3.region()))
                .credentialsProvider(credentialsProvider(emulatorEndpoint.isPresent()))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(emulatorEndpoint.isPresent())
                        .build());
        emulatorEndpoint.ifPresent(builder::endpointOverride);
        return builder.build();
    }

    /**
     * Returns placeholder credentials for an emulator, which ignores them, or AWS's default chain otherwise.
     *
     * @param emulator whether the client talks to a local emulator
     * @return the credentials provider
     */
    private static AwsCredentialsProvider credentialsProvider(boolean emulator) {
        if (emulator) {
            return StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(EMULATOR_ACCESS_KEY_ID, EMULATOR_SECRET_ACCESS_KEY));
        }
        return DefaultCredentialsProvider.builder().build();
    }
}
