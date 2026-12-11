package com.crateo.platform.security.authentication;

import static com.crateo.platform.security.testsupport.SecurityFixtures.expectValidationFailure;
import static com.crateo.platform.security.testsupport.SecurityFixtures.jwt;
import static com.crateo.platform.security.testsupport.SecurityFixtures.validClaims;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;

/**
 * Unit tests for {@code JwtValidators}: {@code standard} checks lifetime, issuer and audience;
 * {@code issuerAndAudience} checks only issuer and audience, so an expired token or one without {@code exp} passes.
 * Both guard their arguments.
 */
class JwtValidatorsTest {

    private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Duration SKEW = Duration.ofSeconds(30);
    private static final Duration LIFETIME = Duration.ofMinutes(15);
    private static final String ISSUER = "https://auth.crateo.test";
    private static final String OTHER_ISSUER = "https://evil.example";
    private static final String AUDIENCE = "crateo-api";
    private static final String OTHER_AUDIENCE = "crateo-refresh";
    private static final String BLANK = " ";

    /**
     * Returns both validators, named for the test report.
     *
     * @return the arguments
     */
    static Stream<Arguments> validators() {
        return Stream.of(
                Arguments.of("standard", JwtValidators.standard(ISSUER, AUDIENCE, SKEW, CLOCK)),
                Arguments.of("issuerAndAudience", JwtValidators.issuerAndAudience(ISSUER, AUDIENCE)));
    }

    /**
     * Returns each change to otherwise valid claims that both validators must refuse.
     *
     * @return the arguments
     */
    static Stream<Arguments> identityFailures() {
        return Stream.of(
                Arguments.of("wrong issuer", change(claims -> claims.put(JwtClaimNames.ISS, OTHER_ISSUER))),
                Arguments.of("no issuer", change(claims -> claims.remove(JwtClaimNames.ISS))),
                Arguments.of("wrong audience",
                        change(claims -> claims.put(JwtClaimNames.AUD, List.of(OTHER_AUDIENCE)))),
                Arguments.of("no audience", change(claims -> claims.remove(JwtClaimNames.AUD))));
    }

    /**
     * Verifies both validators accept a valid token, including one whose {@code aud} lists another audience too.
     *
     * @param name      the validator's name
     * @param validator the validator
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("validators")
    void acceptsValidToken(String name, OAuth2TokenValidator<Jwt> validator) {
        Map<String, Object> claims = claims();
        claims.put(JwtClaimNames.AUD, List.of(OTHER_AUDIENCE, AUDIENCE));

        assertThat(validator.validate(jwt(claims())).hasErrors()).isFalse();
        assertThat(validator.validate(jwt(claims)).hasErrors()).isFalse();
    }

    /**
     * Verifies both validators refuse a wrong or missing issuer or audience.
     *
     * @param name   the failure's name
     * @param change the change to valid claims
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("identityFailures")
    void refusesWrongIdentity(String name, Consumer<Map<String, Object>> change) {
        Map<String, Object> claims = claims();
        change.accept(claims);

        assertThat(JwtValidators.standard(ISSUER, AUDIENCE, SKEW, CLOCK).validate(jwt(claims)).hasErrors()).isTrue();
        assertThat(JwtValidators.issuerAndAudience(ISSUER, AUDIENCE).validate(jwt(claims)).hasErrors()).isTrue();
    }

    /**
     * Verifies {@code standard} accepts a token within the clock skew after {@code exp}, and refuses one past it.
     */
    @Test
    void standardChecksExpiryWithSkew() {
        OAuth2TokenValidator<Jwt> validator = JwtValidators.standard(ISSUER, AUDIENCE, SKEW, CLOCK);

        assertThat(validator.validate(jwt(expiringAt(NOW.minus(SKEW)))).hasErrors()).isFalse();
        assertThat(validator.validate(jwt(expiringAt(NOW.minus(SKEW).minusSeconds(1)))).hasErrors()).isTrue();
    }

    /**
     * Verifies {@code standard} refuses a token with no {@code exp}.
     */
    @Test
    void standardRequiresExpiry() {
        Map<String, Object> claims = claims();
        claims.remove(JwtClaimNames.EXP);

        assertThat(JwtValidators.standard(ISSUER, AUDIENCE, SKEW, CLOCK).validate(jwt(claims)).hasErrors()).isTrue();
    }

    /**
     * Verifies {@code issuerAndAudience} accepts an expired token and one with no {@code exp}, since its caller
     * checks expiry against its own record.
     */
    @Test
    void issuerAndAudienceIgnoresLifetime() {
        OAuth2TokenValidator<Jwt> validator = JwtValidators.issuerAndAudience(ISSUER, AUDIENCE);
        Map<String, Object> noExpiry = claims();
        noExpiry.remove(JwtClaimNames.EXP);

        assertThat(validator.validate(jwt(expiringAt(NOW.minus(LIFETIME)))).hasErrors()).isFalse();
        assertThat(validator.validate(jwt(noExpiry)).hasErrors()).isFalse();
    }

    /**
     * Verifies both builders refuse a blank or null argument.
     */
    @Test
    void guardsArguments() {
        expectValidationFailure(() -> JwtValidators.standard(BLANK, AUDIENCE, SKEW, CLOCK));
        expectValidationFailure(() -> JwtValidators.standard(ISSUER, BLANK, SKEW, CLOCK));
        expectValidationFailure(() -> JwtValidators.standard(ISSUER, AUDIENCE, null, CLOCK));
        expectValidationFailure(() -> JwtValidators.standard(ISSUER, AUDIENCE, SKEW, null));
        expectValidationFailure(() -> JwtValidators.issuerAndAudience(BLANK, AUDIENCE));
        expectValidationFailure(() -> JwtValidators.issuerAndAudience(ISSUER, BLANK));
    }

    /**
     * Returns valid claims issued now by {@code ISSUER} for {@code AUDIENCE}, expiring after {@code LIFETIME}.
     *
     * @return a mutable copy, to adjust per test
     */
    private static Map<String, Object> claims() {
        return expiringAt(NOW.plus(LIFETIME));
    }

    /**
     * Returns valid claims issued one {@code LIFETIME} before {@code expiresAt}.
     *
     * @param expiresAt the {@code exp} claim
     * @return a mutable copy, to adjust per test
     */
    private static Map<String, Object> expiringAt(Instant expiresAt) {
        Map<String, Object> claims = validClaims();
        claims.put(JwtClaimNames.ISS, ISSUER);
        claims.put(JwtClaimNames.AUD, List.of(AUDIENCE));
        claims.put(JwtClaimNames.IAT, expiresAt.minus(LIFETIME));
        claims.put(JwtClaimNames.EXP, expiresAt);
        return claims;
    }

    /**
     * Returns {@code change} typed for a {@code MethodSource} argument.
     *
     * @param change the change to valid claims
     * @return the same change
     */
    private static Consumer<Map<String, Object>> change(Consumer<Map<String, Object>> change) {
        return change;
    }
}
