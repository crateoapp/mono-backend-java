package com.crateo.platform.security.config;

import static com.crateo.platform.security.SecurityConstants.API_PATHS;
import static com.crateo.platform.security.SecurityConstants.CORS_MAX_AGE_SECONDS;
import static com.crateo.platform.security.SecurityConstants.CORS_PATHS;
import static com.crateo.platform.security.SecurityConstants.HANDLER_EXCEPTION_RESOLVER;
import static com.crateo.platform.security.SecurityConstants.HEADER_IDEMPOTENCY_KEY;
import static com.crateo.platform.security.SecurityConstants.JWK_SET_SIZE_LIMIT_BYTES;

import com.crateo.platform.core.actor.CurrentActor;
import com.crateo.platform.security.actor.SecurityCurrentActor;
import com.crateo.platform.security.authentication.AuthVersionCheck;
import com.crateo.platform.security.authentication.CrateoJwtConverter;
import com.crateo.platform.security.config.CrateoSecurityProperties.JwtSettings;
import com.crateo.platform.security.web.PublicPathBearerTokenResolver;
import com.crateo.platform.security.web.RequestScopeFilter;
import com.crateo.platform.security.web.SecurityFailureResponder;
import jakarta.servlet.DispatcherType;
import jakarta.validation.constraints.NotNull;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.util.DefaultResourceRetriever;
import java.net.MalformedURLException;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.data.redis.autoconfigure.LettuceClientConfigurationBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * The one security configuration of the application (AGENTS.md rule 10, design doc §8). Every module's routes sit
 * behind it; no module defines its own.
 *
 * <ul>
 *   <li>Stateless: no session, form login, HTTP Basic or logout. CSRF protection is off because the API reads its
 *       token from the {@code Authorization} header, which a browser never adds by itself; the web app's refresh
 *       cookie is {@code SameSite=Strict}, which protects the one route that uses a cookie.</li>
 *   <li>The configured public paths are open; the rest of {@code /api/v1/**} needs a valid access token; every other
 *       path is refused, so an endpoint nobody meant to expose stays closed.</li>
 *   <li>Access tokens are RS256 JWTs checked against AuthModule's public keys: signature, issuer, audience and
 *       lifetime, then the Crateo claims and immediate revocation.</li>
 *   <li>An authenticated request then runs as its business, with its user and business in the logging context.</li>
 * </ul>
 *
 * <p>Loaded only in a servlet web application: without one there are no HTTP requests to protect, and no Spring MVC
 * to report refusals through. In such a context there is no current actor either, so platform code treats work as a
 * system action.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(CrateoSecurityProperties.class)
public class SecurityConfiguration {

    /**
     * Builds the security filter chain. CSRF protection is off on purpose (Sonar {@code S4502}): see the class
     * documentation.
     *
     * @param http       Spring Security's builder
     * @param properties the bound {@code crateo.security} settings
     * @param jwtDecoder checks access tokens
     * @param converter  turns a checked token into the signed-in user
     * @param responder  answers refused requests with a {@code ProblemDetail}
     * @param cors       the CORS rules
     * @return the chain
     */
    @Bean
    @SuppressWarnings("java:S4502")
    SecurityFilterChain securityFilterChain(@NotNull HttpSecurity http, @NotNull CrateoSecurityProperties properties,
                                            @NotNull JwtDecoder jwtDecoder, @NotNull CrateoJwtConverter converter,
                                            @NotNull SecurityFailureResponder responder,
                                            @NotNull CorsConfigurationSource cors) {
        RequestMatcher publicPaths = publicPaths(properties.publicPaths());
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .cors(corsRules -> corsRules.configurationSource(cors))
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(publicPaths).permitAll()
                        .requestMatchers(API_PATHS).authenticated()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .bearerTokenResolver(new PublicPathBearerTokenResolver(publicPaths,
                                new DefaultBearerTokenResolver()))
                        .authenticationEntryPoint(responder)
                        .accessDeniedHandler(responder)
                        .jwt(jwt -> jwt.decoder(jwtDecoder).jwtAuthenticationConverter(converter)))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(responder)
                        .accessDeniedHandler(responder))
                .addFilterAfter(new RequestScopeFilter(), BearerTokenAuthenticationFilter.class)
                .build();
    }

    /**
     * Creates the access-token decoder: RS256 only, keys from AuthModule's JWKS. Nimbus caches the keys for five
     * minutes and fetches them again when a token names an unknown {@code kid} (at most every 30 seconds), which
     * covers key rotation. Keys are first fetched when the first token arrives, so startup never waits for AuthModule.
     *
     * @param properties the bound {@code crateo.security} settings
     * @return the decoder
     * @throws MalformedURLException when {@code crateo.security.jwt.jwk-set-uri} is not a valid URL
     */
    @Bean
    JwtDecoder jwtDecoder(@NotNull CrateoSecurityProperties properties) throws MalformedURLException {
        JwtSettings settings = properties.jwt();
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSource(jwkSource(settings))
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(tokenValidator(settings));
        return decoder;
    }

    /**
     * Creates the immediate-revocation check.
     *
     * @param redis      the Redis client
     * @param properties the bound {@code crateo.security} settings
     * @return the check
     */
    @Bean
    AuthVersionCheck authVersionCheck(@NotNull StringRedisTemplate redis,
                                      @NotNull CrateoSecurityProperties properties) {
        return new AuthVersionCheck(redis, properties.revocation().enabled());
    }

    /**
     * Sets the Redis command timeout to {@code crateo.security.revocation.timeout}, so a slow Redis can't stall
     * every request on the revocation check. Applies to the shared Redis client, so to every Redis call; the
     * revocation check is the only one for now.
     *
     * @param properties the bound {@code crateo.security} settings
     * @return the customizer Spring Boot applies when it builds the Redis client
     */
    @Bean
    LettuceClientConfigurationBuilderCustomizer redisCommandTimeout(@NotNull CrateoSecurityProperties properties) {
        Duration timeout = properties.revocation().timeout();
        return builder -> builder.commandTimeout(timeout);
    }

    /**
     * Creates the converter from a checked token to the signed-in user.
     *
     * @param authVersionCheck the immediate-revocation check
     * @return the converter
     */
    @Bean
    CrateoJwtConverter crateoJwtConverter(@NotNull AuthVersionCheck authVersionCheck) {
        return new CrateoJwtConverter(authVersionCheck);
    }

    /**
     * Creates the responder for requests the filter chain refuses.
     *
     * @param exceptionResolver Spring MVC's composite exception resolver
     * @return the responder
     */
    @Bean
    SecurityFailureResponder securityFailureResponder(
            @NotNull @Qualifier(HANDLER_EXCEPTION_RESOLVER) HandlerExceptionResolver exceptionResolver) {
        return new SecurityFailureResponder(exceptionResolver);
    }

    /**
     * Creates the {@code CurrentActor} that platform code, such as the outbox, uses to stamp the signed-in user.
     *
     * @return the current actor
     */
    @Bean
    CurrentActor currentActor() {
        return new SecurityCurrentActor();
    }

    /**
     * Creates the CORS rules: the web app's origins may call every route with the methods and headers the API uses,
     * sending cookies (for refresh); the browser may cache the answer for an hour.
     *
     * @param properties the bound {@code crateo.security} settings
     * @return the CORS rules
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource(@NotNull CrateoSecurityProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.cors().allowedOrigins());
        cors.setAllowedMethods(Stream.of(HttpMethod.GET, HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH,
                HttpMethod.DELETE, HttpMethod.OPTIONS).map(HttpMethod::name).toList());
        cors.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, HEADER_IDEMPOTENCY_KEY));
        cors.setAllowCredentials(true);
        cors.setMaxAge(CORS_MAX_AGE_SECONDS);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration(CORS_PATHS, cors);
        return source;
    }

    /**
     * Matches any of the public path patterns.
     *
     * @param patterns the path patterns, e.g. {@code /api/v1/auth/public/**} or {@code /actuator/health/**}
     * @return the matcher
     */
    private static RequestMatcher publicPaths(List<String> patterns) {
        PathPatternRequestMatcher.Builder paths = PathPatternRequestMatcher.withDefaults();
        return new OrRequestMatcher(patterns.stream().map(paths::matcher).toList());
    }

    /**
     * Creates the source of AuthModule's public keys: fetched from {@code jwkSetUri} with the configured connect and
     * read timeout and a size limit, then cached and rate-limited by Nimbus's defaults.
     *
     * @param settings the token settings
     * @return the key source
     * @throws MalformedURLException when {@code jwkSetUri} is not a valid URL
     */
    private static JWKSource<SecurityContext> jwkSource(JwtSettings settings) throws MalformedURLException {
        int timeoutMillis = Math.toIntExact(settings.jwkSetTimeout().toMillis());
        DefaultResourceRetriever retriever =
                new DefaultResourceRetriever(timeoutMillis, timeoutMillis, JWK_SET_SIZE_LIMIT_BYTES);
        return JWKSourceBuilder.create(settings.jwkSetUri().toURL(), retriever).build();
    }

    /**
     * Creates the token checks that run after the signature: lifetime (with clock skew; {@code exp} required),
     * issuer, and audience. A missing {@code aud} fails too: {@code JwtClaimValidator} rejects an absent claim before
     * its test runs.
     *
     * @param settings the token settings
     * @return the combined checks
     */
    private static OAuth2TokenValidator<Jwt> tokenValidator(JwtSettings settings) {
        JwtTimestampValidator lifetime = new JwtTimestampValidator(settings.clockSkew());
        lifetime.setAllowEmptyExpiryClaim(false);
        return new DelegatingOAuth2TokenValidator<>(
                lifetime,
                new JwtIssuerValidator(settings.issuer()),
                new JwtClaimValidator<Collection<String>>(JwtClaimNames.AUD,
                        audience -> audience.contains(settings.audience())));
    }
}
