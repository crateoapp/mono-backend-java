package com.crateo.platform.security.config;

import static com.crateo.platform.security.SecurityConstants.DEFAULT_CLOCK_SKEW;
import static com.crateo.platform.security.SecurityConstants.DEFAULT_JWK_SET_TIMEOUT;
import static com.crateo.platform.security.SecurityConstants.DEFAULT_REVOCATION_TIMEOUT;
import static com.crateo.platform.security.testsupport.SecurityTestConstants.AUDIENCE;
import static com.crateo.platform.security.testsupport.SecurityTestConstants.ISSUER;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

/**
 * Tests that {@code crateo.security} binds with its defaults, and that a missing or blank required value stops
 * startup instead of leaving an endpoint open or every token rejected.
 */
class CrateoSecurityPropertiesTest {

    private static final String JWK_SET_URI = "http://localhost:8090/api/v1/auth/public/.well-known/jwks.json";
    private static final String PUBLIC_PATH = "/api/v1/auth/public/**";
    private static final String JWK_SET_URI_PROPERTY = "crateo.security.jwt.jwk-set-uri=";
    private static final String ISSUER_PROPERTY = "crateo.security.jwt.issuer=";
    private static final String AUDIENCE_PROPERTY = "crateo.security.jwt.audience=";
    private static final String PUBLIC_PATH_PROPERTY = "crateo.security.public-paths[0]=";
    private static final String BLANK = " ";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfig.class);

    /**
     * Verifies the required settings bind, and every optional one takes its default: 15 s clock skew, 5 s key
     * fetch timeout, no CORS origins, revocation on with a 250 ms timeout.
     */
    @Test
    void requiredSettingsBindWithDefaults() {
        runner.withPropertyValues(required()).run(context -> {
            CrateoSecurityProperties properties = context.getBean(CrateoSecurityProperties.class);

            assertThat(properties.jwt().jwkSetUri()).isEqualTo(URI.create(JWK_SET_URI));
            assertThat(properties.jwt().issuer()).isEqualTo(ISSUER);
            assertThat(properties.jwt().audience()).isEqualTo(AUDIENCE);
            assertThat(properties.jwt().clockSkew()).isEqualTo(duration(DEFAULT_CLOCK_SKEW));
            assertThat(properties.jwt().jwkSetTimeout()).isEqualTo(duration(DEFAULT_JWK_SET_TIMEOUT));
            assertThat(properties.publicPaths()).containsExactly(PUBLIC_PATH);
            assertThat(properties.cors().allowedOrigins()).isEmpty();
            assertThat(properties.revocation().enabled()).isTrue();
            assertThat(properties.revocation().timeout()).isEqualTo(duration(DEFAULT_REVOCATION_TIMEOUT));
        });
    }

    /**
     * Verifies startup fails when a required setting is left out.
     *
     * @param omitted the setting left out
     */
    @ParameterizedTest
    @ValueSource(strings = {JWK_SET_URI_PROPERTY, ISSUER_PROPERTY, AUDIENCE_PROPERTY, PUBLIC_PATH_PROPERTY})
    void omittedRequiredSettingStopsStartup(String omitted) {
        String[] others = Arrays.stream(required()).filter(property -> !property.startsWith(omitted))
                .toArray(String[]::new);

        runner.withPropertyValues(others).run(CrateoSecurityPropertiesTest::assertValidationFailed);
    }

    /**
     * Verifies startup fails when a required text setting is blank.
     *
     * @param blank the setting, without its value
     */
    @ParameterizedTest
    @ValueSource(strings = {ISSUER_PROPERTY, AUDIENCE_PROPERTY, PUBLIC_PATH_PROPERTY})
    void blankRequiredSettingStopsStartup(String blank) {
        runner.withPropertyValues(required()).withPropertyValues(blank + BLANK)
                .run(CrateoSecurityPropertiesTest::assertValidationFailed);
    }

    /**
     * Asserts that the context failed to start because the settings were invalid.
     *
     * @param context the context
     */
    private static void assertValidationFailed(AssertableApplicationContext context) {
        assertThat(context).hasFailed();
        assertThat(context.getStartupFailure()).rootCause().isInstanceOf(BindValidationException.class);
    }

    /**
     * Returns the required settings, all valid.
     *
     * @return the property assignments
     */
    private static String[] required() {
        return List.of(JWK_SET_URI_PROPERTY + JWK_SET_URI, ISSUER_PROPERTY + ISSUER, AUDIENCE_PROPERTY + AUDIENCE,
                PUBLIC_PATH_PROPERTY + PUBLIC_PATH).toArray(String[]::new);
    }

    /**
     * Parses a default duration the way Spring Boot does.
     *
     * @param text the duration text, e.g. {@code 15s}
     * @return the duration
     */
    private static Duration duration(String text) {
        return DurationStyle.detectAndParse(text);
    }

    /**
     * Binds {@code crateo.security} only.
     */
    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(CrateoSecurityProperties.class)
    static class PropertiesConfig {
    }
}
