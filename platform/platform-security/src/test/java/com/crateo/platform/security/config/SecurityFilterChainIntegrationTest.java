package com.crateo.platform.security.config;

import static com.crateo.platform.core.web.ProblemConstants.PROBLEM_CODE;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static com.crateo.platform.security.SecurityConstants.AUTH_VERSION_KEY_FORMAT;
import static com.crateo.platform.security.SecurityConstants.BEARER_CHALLENGE;
import static com.crateo.platform.security.SecurityConstants.CLAIM_ACL;
import static com.crateo.platform.security.SecurityConstants.CLAIM_AUTH_VERSION;
import static com.crateo.platform.security.SecurityConstants.CLAIM_BUSINESS_ID;
import static com.crateo.platform.security.SecurityConstants.DETAIL_FORBIDDEN;
import static com.crateo.platform.security.SecurityConstants.DETAIL_UNAUTHENTICATED;
import static com.crateo.platform.security.testsupport.SecurityTestConstants.AUDIENCE;
import static com.crateo.platform.security.testsupport.SecurityTestConstants.ISSUER;
import static com.crateo.platform.security.testsupport.SecurityTestConstants.KEY_ID;
import static com.crateo.platform.security.testsupport.SecurityTestConstants.OTHER_AUDIENCE;
import static com.crateo.platform.security.testsupport.SecurityTestConstants.OTHER_ISSUER;
import static com.crateo.platform.security.testsupport.SecurityTestConstants.OTHER_KEY_ID;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static com.crateo.platform.test.containers.ContainerConstants.REDIS_PORT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.core.actor.CurrentActor;
import com.crateo.platform.core.cache.CachingTemplateService;
import com.crateo.platform.core.cache.RedisCachingTemplateService;
import com.crateo.platform.core.config.ClockConfiguration;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.platform.core.web.ProblemDetailsHandler;
import com.crateo.platform.security.SecurityConstants;
import com.crateo.platform.security.actor.SecurityCurrentActor;
import com.crateo.platform.security.authentication.CrateoJwtConverter;
import com.crateo.platform.security.authorization.Authz;
import com.crateo.platform.security.web.SecurityFailureResponder;
import com.crateo.platform.security.testsupport.JwksServer;
import com.crateo.platform.security.testsupport.TestTokens;
import com.crateo.platform.security.web.SecurityProblemDetailsHandler;
import com.crateo.platform.test.containers.RedisContainer;
import com.crateo.platform.test.containers.TestContainers;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jwt.JWTClaimsSet;
import io.lettuce.core.RedisURI;
import jakarta.servlet.Filter;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.context.AbstractSecurityWebApplicationInitializer;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Drives the real security filter chain with real RS256 tokens, keys served from a local JWKS endpoint, and a real
 * Redis for revocation. Proves who gets in (a valid, unrevoked token; anyone on a public path), who is turned away
 * with which problem ({@code 401} for every kind of bad token, {@code 403} for a forbidden path or method), that an
 * authenticated request runs as its business, and the CORS rules.
 */
@SpringBootTest(classes = SecurityFilterChainIntegrationTest.TestApplication.class)
@Tag(INTEGRATION)
@Testcontainers
class SecurityFilterChainIntegrationTest {

    private static final String JWK_SET_URI_PROPERTY = "crateo.security.jwt.jwk-set-uri";
    private static final String ISSUER_PROPERTY = "crateo.security.jwt.issuer";
    private static final String AUDIENCE_PROPERTY = "crateo.security.jwt.audience";
    private static final String PUBLIC_PATH_PROPERTY = "crateo.security.public-paths[0]";
    private static final String ALLOWED_ORIGIN_PROPERTY = "crateo.security.cors.allowed-origins[0]";
    private static final String REDIS_HOST_PROPERTY = "spring.data.redis.host";
    private static final String REDIS_PORT_PROPERTY = "spring.data.redis.port";
    /** No OpenTelemetry collector runs in tests. */
    private static final String OTLP_METRICS_PROPERTY = "management.otlp.metrics.export.enabled";
    private static final String WHOAMI_PATH = "/probe/api/v1/whoami";
    private static final String DENIED_PATH = "/probe/api/v1/denied";
    private static final String ADJUST_PATH = "/probe/api/v1/stock/{locationId}/adjust";
    private static final String CAN_ADJUST_STOCK = "@authz.can('STOCK_ADJUST', #locationId)";
    private static final UUID ASSIGNED_LOCATION = UUID.fromString("0190a1b2-0000-7000-8000-00000000000a");
    private static final UUID OTHER_LOCATION = UUID.fromString("0190a1b2-0000-7000-8000-00000000000b");
    private static final String PUBLIC_PATH = "/probe/api/v1/public/ping";
    private static final String PUBLIC_PATTERN = "/*/api/v1/public/**";
    private static final String OUTSIDE_PATH = "/outside/ping";
    private static final String UNPREFIXED_PATH = "/api/v1/ping";
    private static final String ALLOWED_ORIGIN = "https://app.crateo.test";
    private static final String OTHER_ORIGIN = "https://evil.example";
    private static final String BEARER_FORMAT = "Bearer %s";
    private static final String NOT_A_JWT = "not-a-jwt";
    private static final String NOT_A_UUID = "ikeja";
    private static final String PONG = "pong";
    private static final Duration LONG_EXPIRED = Duration.ofMinutes(1);
    private static final Duration JUST_EXPIRED = Duration.ofSeconds(5);
    private static final Duration TOKEN_LIFETIME = Duration.ofMinutes(15);
    private static final long NEWER_VERSION = 1L;
    private static final long TOKEN_VERSION = 0L;
    private static final String JSON_CODE = "$." + PROBLEM_CODE;
    private static final String JSON_DETAIL = "$.detail";
    private static final String JSON_TENANT = "$.tenant";
    private static final String JSON_ACTOR = "$.actor";
    private static final String JSON_MDC_BUSINESS = "$.mdcBusinessId";
    private static final String JSON_MDC_USER = "$.mdcUserId";
    private static final String JSON_TENANT_PRESENT = "$.tenantPresent";

    private static final TestTokens TOKENS = newTokens(KEY_ID);
    private static final TestTokens OTHER_TOKENS = newTokens(OTHER_KEY_ID);
    private static final JwksServer JWKS = new JwksServer(TOKENS.jwks());

    @Container
    private static final RedisContainer REDIS = TestContainers.redis();

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private CachingTemplateService cachingTemplateService;

    private MockMvc mvc;
    private UUID userId;
    private UUID businessId;

    /**
     * Points the chain at the local JWKS and Redis, with the test's issuer, audience, public path and web origin.
     *
     * @param registry the dynamic property registry
     */
    @DynamicPropertySource
    static void securityProperties(DynamicPropertyRegistry registry) {
        registry.add(JWK_SET_URI_PROPERTY, JWKS::uri);
        registry.add(ISSUER_PROPERTY, () -> ISSUER);
        registry.add(AUDIENCE_PROPERTY, () -> AUDIENCE);
        registry.add(PUBLIC_PATH_PROPERTY, () -> PUBLIC_PATTERN);
        registry.add(ALLOWED_ORIGIN_PROPERTY, () -> ALLOWED_ORIGIN);
        registry.add(REDIS_HOST_PROPERTY, REDIS::getHost);
        registry.add(REDIS_PORT_PROPERTY, () -> REDIS.getMappedPort(REDIS_PORT));
        registry.add(OTLP_METRICS_PROPERTY, () -> false);
    }

    /**
     * Stops the JWKS server.
     */
    @AfterAll
    static void stopJwks() {
        JWKS.close();
    }

    /**
     * Builds MockMvc with the security filter chain in front, and picks a new user and business, so no test sees
     * another's revocation version.
     */
    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean(AbstractSecurityWebApplicationInitializer.DEFAULT_FILTER_NAME,
                        Filter.class))
                .build();
        userId = Ids.newId();
        businessId = Ids.newId();
    }

    /**
     * Verifies a request without a token is refused with {@code 401 COMMON_UNAUTHENTICATED} and a bare bearer
     * challenge.
     *
     * @throws Exception when the request fails
     */
    @Test
    void noTokenIsUnauthorized() throws Exception {
        expectUnauthorized(mvc.perform(get(WHOAMI_PATH)));
    }

    /**
     * Verifies a valid token gets in, and the request runs as the token's business, with its user as the current
     * actor and both IDs in the logging context.
     *
     * @throws Exception when the request fails
     */
    @Test
    void validTokenRunsAsItsBusiness() throws Exception {
        mvc.perform(get(WHOAMI_PATH).header(HttpHeaders.AUTHORIZATION, bearer(TOKENS.sign(claims()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath(JSON_TENANT).value(businessId.toString()))
                .andExpect(jsonPath(JSON_ACTOR).value(userId.toString()))
                .andExpect(jsonPath(JSON_MDC_BUSINESS).value(businessId.toString()))
                .andExpect(jsonPath(JSON_MDC_USER).value(userId.toString()));
    }

    /**
     * Verifies an authenticated response tells browsers and proxies not to store it, so one user's data, such as a
     * member list, is never served from a cache to another.
     *
     * @throws Exception when the request fails
     */
    @Test
    void authenticatedResponseIsNotStored() throws Exception {
        mvc.perform(get(WHOAMI_PATH).header(HttpHeaders.AUTHORIZATION, bearer(TOKENS.sign(claims()))))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL,
                        Matchers.containsString(CacheControl.noStore().getHeaderValue())));
    }

    /**
     * Lists every kind of token that must be refused.
     *
     * @return a description and the token
     * @throws JOSEException when signing fails
     */
    static Stream<Arguments> badTokens() throws JOSEException {
        UUID user = Ids.newId();
        UUID business = Ids.newId();
        return Stream.of(
                Arguments.of("expired", TOKENS.sign(expired(TestTokens.validClaims(user, business), LONG_EXPIRED))),
                Arguments.of("no expiry", TOKENS.sign(TestTokens.validClaims(user, business)
                        .expirationTime(null))),
                Arguments.of("wrong issuer", TOKENS.sign(TestTokens.validClaims(user, business)
                        .issuer(OTHER_ISSUER))),
                Arguments.of("wrong audience", TOKENS.sign(TestTokens.validClaims(user, business)
                        .audience(OTHER_AUDIENCE))),
                Arguments.of("no audience", TOKENS.sign(TestTokens.validClaims(user, business)
                        .audience((String) null))),
                Arguments.of("HS256", TestTokens.signHs256(TestTokens.validClaims(user, business))),
                Arguments.of("unknown key", OTHER_TOKENS.sign(TestTokens.validClaims(user, business))),
                Arguments.of("malformed claim", TOKENS.sign(TestTokens.validClaims(user, business)
                        .claim(CLAIM_BUSINESS_ID, NOT_A_UUID))),
                Arguments.of("not a JWT", NOT_A_JWT));
    }

    /**
     * Verifies each bad token is refused with the same {@code 401}, never saying what was wrong.
     *
     * @param description what is wrong, for the test name
     * @param token       the token
     * @throws Exception when the request fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("badTokens")
    void badTokenIsUnauthorized(String description, String token) throws Exception {
        expectUnauthorized(mvc.perform(get(WHOAMI_PATH).header(HttpHeaders.AUTHORIZATION, bearer(token))));
    }

    /**
     * Verifies a token that expired within the clock skew is still accepted.
     *
     * @throws Exception when the request fails
     */
    @Test
    void tokenExpiredWithinClockSkewIsAccepted() throws Exception {
        String token = TOKENS.sign(expired(claims(), JUST_EXPIRED));

        mvc.perform(get(WHOAMI_PATH).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk());
    }

    /**
     * Verifies a token issued before AuthModule bumped the user's authorization version is refused.
     *
     * @throws Exception when the request fails
     */
    @Test
    void revokedTokenIsUnauthorized() throws Exception {
        storeAuthVersion(NEWER_VERSION);
        String token = TOKENS.sign(claims().claim(CLAIM_AUTH_VERSION, TOKEN_VERSION));

        expectUnauthorized(mvc.perform(get(WHOAMI_PATH).header(HttpHeaders.AUTHORIZATION, bearer(token))));
    }

    /**
     * Verifies a token issued at the user's current authorization version is accepted.
     *
     * @throws Exception when the request fails
     */
    @Test
    void currentVersionTokenIsAccepted() throws Exception {
        storeAuthVersion(TOKEN_VERSION);
        String token = TOKENS.sign(claims().claim(CLAIM_AUTH_VERSION, TOKEN_VERSION));

        mvc.perform(get(WHOAMI_PATH).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk());
    }

    /**
     * Verifies a {@code @PreAuthorize} refusal is a {@code 403 COMMON_FORBIDDEN} problem.
     *
     * @throws Exception when the request fails
     */
    @Test
    void methodSecurityDenialIsForbidden() throws Exception {
        expectForbidden(mvc.perform(get(DENIED_PATH).header(HttpHeaders.AUTHORIZATION,
                bearer(TOKENS.sign(claims())))));
    }

    /**
     * Lists who may adjust stock where: an Owner of every location anywhere, a Manager only at their location, Sales
     * nowhere.
     *
     * @return the {@code acl} key, the role held there, the location acted on, and the expected status
     */
    static Stream<Arguments> stockAdjusters() {
        String assigned = ASSIGNED_LOCATION.toString();
        return Stream.of(
                Arguments.of(ALL_LOCATIONS, Role.OWNER, OTHER_LOCATION, HttpStatus.OK),
                Arguments.of(assigned, Role.MANAGER, ASSIGNED_LOCATION, HttpStatus.OK),
                Arguments.of(assigned, Role.MANAGER, OTHER_LOCATION, HttpStatus.FORBIDDEN),
                Arguments.of(assigned, Role.SALES, ASSIGNED_LOCATION, HttpStatus.FORBIDDEN));
    }

    /**
     * Verifies {@code @PreAuthorize} with the {@code authz} bean checks the token's role at the location acted on.
     *
     * @param location the {@code acl} key the role is held for
     * @param role     the role held there
     * @param target   the location acted on
     * @param expected the expected status
     * @throws Exception when the request fails
     */
    @ParameterizedTest(name = "{1} at {0} adjusting {2} -> {3}")
    @MethodSource("stockAdjusters")
    void permissionIsCheckedAtLocation(String location, Role role, UUID target, HttpStatus expected)
            throws Exception {
        String token = TOKENS.sign(claims().claim(CLAIM_ACL, Map.of(location, role.name())));

        mvc.perform(get(ADJUST_PATH, target).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().is(expected.value()));
    }

    /**
     * Verifies a path outside the API is refused even with a valid token.
     *
     * @throws Exception when the request fails
     */
    @Test
    void pathOutsideApiIsForbiddenWithToken() throws Exception {
        expectForbidden(mvc.perform(get(OUTSIDE_PATH).header(HttpHeaders.AUTHORIZATION,
                bearer(TOKENS.sign(claims())))));
    }

    /**
     * Verifies an API path without a module segment is refused even with a valid token.
     *
     * @throws Exception when the request fails
     */
    @Test
    void pathWithoutModuleIsForbiddenWithToken() throws Exception {
        expectForbidden(mvc.perform(get(UNPREFIXED_PATH).header(HttpHeaders.AUTHORIZATION,
                bearer(TOKENS.sign(claims())))));
    }

    /**
     * Verifies a path outside the API asks for a token when there is none.
     *
     * @throws Exception when the request fails
     */
    @Test
    void pathOutsideApiIsUnauthorizedWithoutToken() throws Exception {
        expectUnauthorized(mvc.perform(get(OUTSIDE_PATH)));
    }

    /**
     * Verifies a public path works without a token, with no tenant scope.
     *
     * @throws Exception when the request fails
     */
    @Test
    void publicPathNeedsNoToken() throws Exception {
        mvc.perform(get(PUBLIC_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath(JSON_TENANT_PRESENT).value(false));
    }

    /**
     * Verifies a bad token sent to a public path is ignored rather than refused, so an expired token never blocks
     * sign-in or refresh.
     *
     * @throws Exception when the request fails
     */
    @Test
    void publicPathIgnoresBadToken() throws Exception {
        mvc.perform(get(PUBLIC_PATH).header(HttpHeaders.AUTHORIZATION, bearer(NOT_A_JWT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath(JSON_TENANT_PRESENT).value(false));
    }

    /**
     * Verifies the web app's origin may call the API from the browser.
     *
     * @throws Exception when the request fails
     */
    @Test
    void allowedOriginPassesPreflight() throws Exception {
        mvc.perform(preflight(ALLOWED_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED_ORIGIN))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, Boolean.TRUE.toString()));
    }

    /**
     * Verifies any other origin is refused by the browser's preflight.
     *
     * @throws Exception when the request fails
     */
    @Test
    void otherOriginFailsPreflight() throws Exception {
        mvc.perform(preflight(OTHER_ORIGIN))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    /**
     * Verifies Spring Boot does not create its default in-memory user and generated password.
     */
    @Test
    void noGeneratedUser() {
        assertThat(context.getBeanNamesForType(UserDetailsService.class)).isEmpty();
    }

    /**
     * Verifies the revocation timeout is not applied to the shared Redis client: other Redis users keep Lettuce's
     * default command timeout.
     */
    @Test
    void sharedRedisClientKeepsDefaultTimeout() {
        LettuceConnectionFactory factory = context.getBean(LettuceConnectionFactory.class);

        assertThat(factory.getClientConfiguration().getCommandTimeout()).isEqualTo(RedisURI.DEFAULT_TIMEOUT_DURATION);
    }

    /**
     * Returns the claims of a valid token for this test's user and business.
     *
     * @return the claims
     */
    private JWTClaimsSet.Builder claims() {
        return TestTokens.validClaims(userId, businessId);
    }

    /**
     * Makes {@code claims} those of a token that expired {@code ago}: issued one lifetime before that, as a real
     * expired token would be (a token can't expire before it was issued).
     *
     * @param claims the claims to change
     * @param ago    how long ago it expired
     * @return the same claims
     */
    private static JWTClaimsSet.Builder expired(JWTClaimsSet.Builder claims, Duration ago) {
        Instant expiry = Instant.now().minus(ago);
        return claims.issueTime(Date.from(expiry.minus(TOKEN_LIFETIME))).expirationTime(Date.from(expiry));
    }

    /**
     * Stores the user's current authorization version under the key {@code getKey} builds, as AuthModule does when it
     * revokes access.
     *
     * @param version the version
     */
    private void storeAuthVersion(long version) {
        String key = cachingTemplateService.getKey(String.format(AUTH_VERSION_KEY_FORMAT, userId));
        redis.opsForValue().set(key, String.valueOf(version));
    }

    /**
     * Builds a CORS preflight for the whoami route from {@code origin}.
     *
     * @param origin the browser origin
     * @return the request
     */
    private static MockHttpServletRequestBuilder preflight(String origin) {
        return options(WHOAMI_PATH)
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.GET.name())
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, HttpHeaders.AUTHORIZATION);
    }

    /**
     * Returns an {@code Authorization} header value for {@code token}.
     *
     * @param token the token
     * @return the header value
     */
    private static String bearer(String token) {
        return String.format(BEARER_FORMAT, token);
    }

    /**
     * Asserts a {@code 401 COMMON_UNAUTHENTICATED} problem with a bare bearer challenge.
     *
     * @param result the response
     * @throws Exception when reading the response fails
     */
    private static void expectUnauthorized(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, BEARER_CHALLENGE))
                .andExpect(jsonPath(JSON_CODE).value(CommonErrorCode.UNAUTHENTICATED.code()))
                .andExpect(jsonPath(JSON_DETAIL).value(DETAIL_UNAUTHENTICATED));
    }

    /**
     * Asserts a {@code 403 COMMON_FORBIDDEN} problem.
     *
     * @param result the response
     * @throws Exception when reading the response fails
     */
    private static void expectForbidden(ResultActions result) throws Exception {
        result.andExpect(status().is(HttpStatus.FORBIDDEN.value()))
                .andExpect(jsonPath(JSON_CODE).value(CommonErrorCode.FORBIDDEN.code()))
                .andExpect(jsonPath(JSON_DETAIL).value(DETAIL_FORBIDDEN));
    }

    /**
     * Creates test tokens with a new key, for a static field.
     *
     * @param keyId the key's {@code kid}
     * @return the tokens
     */
    private static TestTokens newTokens(String keyId) {
        try {
            return new TestTokens(keyId);
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * The application under test: the security configuration and the security components it uses, the Redis cache,
     * the shared {@code Clock}, both problem handlers and the probe endpoints, with Spring Boot's auto-configuration
     * minus the database (platform-core puts JPA on the classpath).
     */
    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = DataSourceAutoConfiguration.class)
    @Import({SecurityConfiguration.class, CrateoJwtConverter.class, SecurityFailureResponder.class, Authz.class,
            SecurityCurrentActor.class, RedisCachingTemplateService.class, ClockConfiguration.class,
            SecurityProblemDetailsHandler.class, ProblemDetailsHandler.class, ProbeController.class})
    static class TestApplication {
    }

    /**
     * What a request sees inside the chain.
     *
     * @param tenant        the business it runs as
     * @param actor         the current actor
     * @param mdcBusinessId the business ID in the logging context
     * @param mdcUserId     the user ID in the logging context
     */
    record WhoAmI(UUID tenant, @Nullable UUID actor, @Nullable String mdcBusinessId, @Nullable String mdcUserId) {
    }

    /**
     * What a public request sees.
     *
     * @param tenantPresent whether it runs as any business
     * @param reply         a fixed reply
     */
    record PublicPing(boolean tenantPresent, String reply) {
    }

    /**
     * Test-only endpoints, one per kind of route.
     */
    @RestController
    static class ProbeController {

        private final CurrentActor currentActor;

        /**
         * Creates the controller.
         *
         * @param currentActor the current actor
         */
        ProbeController(CurrentActor currentActor) {
            this.currentActor = currentActor;
        }

        /**
         * Returns the tenant, actor and logging context the request runs with.
         *
         * @return what the request sees
         */
        @GetMapping(WHOAMI_PATH)
        WhoAmI whoAmI() {
            return new WhoAmI(TenantContext.current().value(), currentActor.userId().orElse(null),
                    MDC.get(SecurityConstants.MDC_BUSINESS_ID), MDC.get(SecurityConstants.MDC_USER_ID));
        }

        /**
         * Is never allowed.
         *
         * @return never
         */
        @GetMapping(DENIED_PATH)
        @PreAuthorize("denyAll()")
        String denied() {
            return PONG;
        }

        /**
         * Adjusts stock at {@code locationId}, for callers holding {@code STOCK_ADJUST} there.
         *
         * @param locationId the location acted on
         * @return a fixed reply
         */
        @GetMapping(ADJUST_PATH)
        @PreAuthorize(CAN_ADJUST_STOCK)
        String adjust(@PathVariable UUID locationId) {
            return PONG;
        }

        /**
         * Answers without a token.
         *
         * @return whether a tenant is set, and a fixed reply
         */
        @GetMapping(PUBLIC_PATH)
        PublicPing publicPing() {
            return new PublicPing(TenantContext.currentIfPresent().isPresent(), PONG);
        }

        /**
         * A route outside {@code /<module>/api/v1}, which the chain must refuse.
         *
         * @return a fixed reply
         */
        @GetMapping(OUTSIDE_PATH)
        String outside() {
            return PONG;
        }

        /**
         * An API route with no module segment, which the chain must refuse.
         *
         * @return a fixed reply
         */
        @GetMapping(UNPREFIXED_PATH)
        String unprefixed() {
            return PONG;
        }
    }
}
