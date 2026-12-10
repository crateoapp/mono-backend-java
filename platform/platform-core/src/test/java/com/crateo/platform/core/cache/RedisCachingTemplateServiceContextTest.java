package com.crateo.platform.core.cache;

import static com.crateo.platform.core.cache.CacheConstants.MIN_CACHE_TIMEOUT_MILLIS;
import static com.crateo.platform.core.cache.CacheConstants.MIN_CACHE_TTL_SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import jakarta.validation.ConstraintViolationException;
import java.time.Duration;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests the {@code RedisCachingTemplateService} component in a minimal Spring context: it is the {@code @Primary}
 * {@code CachingTemplateService}, proxied so the interface's constraints (blank keys, {@code null}s, a TTL or timeout
 * under its floor) are checked before Redis is called, the {@code async} overloads included. Redis is a mock that is
 * never reached.
 */
class RedisCachingTemplateServiceContextTest {

    private static final String KEY = "crateo:test:cache:value";
    private static final String BLANK = "   ";
    private static final String VALUE = "value";
    private static final String OTHER_BEAN = "otherCachingTemplateService";
    private static final Duration TTL = Duration.ofSeconds(MIN_CACHE_TTL_SECONDS);
    private static final Duration SHORT_TTL = TTL.minusMillis(1);
    private static final Duration TIMEOUT = Duration.ofMillis(MIN_CACHE_TIMEOUT_MILLIS);
    private static final Duration SHORT_TIMEOUT = TIMEOUT.minusMillis(1);
    private static final TypeReference<String> STRING_TYPE = new TypeReference<>() {
    };

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withBean(ReactiveStringRedisTemplate.class, () -> mock(ReactiveStringRedisTemplate.class))
            .withBean(JsonMapper.class, () -> JsonMapper.builder().build())
            .withUserConfiguration(RedisCachingTemplateService.class);

    /**
     * Verifies the context has exactly one {@code CachingTemplateService}, proxied for method validation.
     */
    @Test
    void providesProxiedService() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(CachingTemplateService.class);
            assertThat(AopUtils.isCglibProxy(context.getBean(CachingTemplateService.class))).isTrue();
        });
    }

    /**
     * Verifies a module's own {@code CachingTemplateService}, under another bean name, doesn't displace this one for
     * injection by type.
     */
    @Test
    void isPrimaryNextToAnotherImplementation() {
        runner.withBean(OTHER_BEAN, CachingTemplateService.class, () -> mock(CachingTemplateService.class))
                .run(context -> assertThat(AopUtils.getTargetClass(context.getBean(CachingTemplateService.class)))
                        .isEqualTo(RedisCachingTemplateService.class));
    }

    /**
     * Verifies both {@code set} forms reject a {@code null} value, a blank key, a {@code null} or too short TTL, and
     * a {@code null} or too short timeout.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void setArgumentsAreValidated() {
        runner.run(context -> {
            CachingTemplateService cachingTemplateService =context.getBean(CachingTemplateService.class);
            for (boolean async : new boolean[] {false, true}) {
                assertConstraintViolation(() -> cachingTemplateService.set(async, null, KEY, TTL, TIMEOUT));
                assertConstraintViolation(() -> cachingTemplateService.set(async, VALUE, BLANK, TTL, TIMEOUT));
                assertConstraintViolation(() -> cachingTemplateService.set(async, VALUE, KEY, null, TIMEOUT));
                assertConstraintViolation(() -> cachingTemplateService.set(async, VALUE, KEY, SHORT_TTL, TIMEOUT));
                assertConstraintViolation(() -> cachingTemplateService.set(async, VALUE, KEY, TTL, null));
                assertConstraintViolation(() -> cachingTemplateService.set(async, VALUE, KEY, TTL, SHORT_TIMEOUT));
            }
            assertConstraintViolation(() -> cachingTemplateService.set(VALUE, KEY, SHORT_TTL, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.set(VALUE, KEY, TTL, SHORT_TIMEOUT));
        });
    }

    /**
     * Verifies both {@code get} forms reject a blank key, a {@code null} type, and a {@code null} or too short
     * timeout.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void getArgumentsAreValidated() {
        runner.run(context -> {
            CachingTemplateService cachingTemplateService =context.getBean(CachingTemplateService.class);
            assertConstraintViolation(() -> cachingTemplateService.get(BLANK, String.class, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.get(KEY, (Class<String>) null, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.get(KEY, String.class, null));
            assertConstraintViolation(() -> cachingTemplateService.get(KEY, String.class, SHORT_TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.get(BLANK, STRING_TYPE, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.get(KEY, (TypeReference<String>) null, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.get(KEY, STRING_TYPE, SHORT_TIMEOUT));
        });
    }

    /**
     * Verifies both {@code remove} and both {@code removeByPattern} forms reject a blank key or pattern and a
     * {@code null} or too short timeout.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void removeArgumentsAreValidated() {
        runner.run(context -> {
            CachingTemplateService cachingTemplateService =context.getBean(CachingTemplateService.class);
            assertConstraintViolation(() -> cachingTemplateService.remove(BLANK, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.remove(KEY, SHORT_TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.remove(true, BLANK, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.remove(true, KEY, null));
            assertConstraintViolation(() -> cachingTemplateService.removeByPattern(BLANK, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.removeByPattern(KEY, SHORT_TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.removeByPattern(true, BLANK, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.removeByPattern(true, KEY, null));
        });
    }

    /**
     * Verifies a timeout at the floor passes validation and reaches the implementation, which reports the mocked
     * Redis's missing answer as a miss instead of throwing.
     */
    @Test
    void floorTimeoutIsAccepted() {
        runner.run(context -> assertThat(context.getBean(CachingTemplateService.class).get(KEY, String.class, TIMEOUT))
                .isEmpty());
    }

    /**
     * Asserts {@code call} is rejected by method validation with {@code ConstraintViolationException}.
     *
     * @param call the proxied call
     */
    private static void assertConstraintViolation(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(ConstraintViolationException.class);
    }
}
