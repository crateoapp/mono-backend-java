package com.crateo.verification.core.config;

import static com.crateo.verification.core.constant.ChallengeConstants.VERIFICATION_SECURE_RANDOM;

import java.security.SecureRandom;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires VerificationModule's settings and the random source its tokens come from.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(VerificationProperties.class)
public class VerificationConfiguration {

    /**
     * Creates the random source for tokens: the platform's default strong generator, which never blocks on Linux.
     * A bean, so tests can supply a predictable one.
     *
     * @return the random source
     */
    @Bean(name = VERIFICATION_SECURE_RANDOM)
    SecureRandom verificationSecureRandom() {
        return new SecureRandom();
    }
}
