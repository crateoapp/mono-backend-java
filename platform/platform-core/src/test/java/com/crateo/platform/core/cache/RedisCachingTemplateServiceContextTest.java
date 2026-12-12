package com.crateo.platform.core.cache;

import static com.crateo.platform.core.cache.CacheConstants.CACHE_KEY_PREFIX;
import static com.crateo.platform.core.cache.CacheConstants.MIN_CACHE_TIMEOUT_MILLIS;
import static com.crateo.platform.core.cache.CacheConstants.MIN_CACHE_TTL_SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import jakarta.validation.ConstraintViolationException;
import java.time.Duration;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import reactor.core.publisher.Flux;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests the {@code RedisCachingTemplateService} component in a minimal Spring context: it is the {@code @Primary}
 * {@code CachingTemplateService}, proxied so the interface's constraints (blank keys or keys outside
 * {@code CACHE_KEY_PREFIX}, {@code null}s, a TTL or timeout under its floor) are checked before Redis is called, the
 * {@code async} overloads included; and {@code getKey} adds the prefix. The same bean is the
 * {@code GenerationalCachingTemplateService}: plain keys and patterns are kept out of the generational space, and the
 * generational methods' constraints are checked too. Redis is a mock that is never reached, except where noted.
 */
class RedisCachingTemplateServiceContextTest {

    private static final String KEY = "crateo:test:value";
    /** A key without {@code CACHE_KEY_PREFIX}, as a caller passes it to {@code getKey}. */
    private static final String UNPREFIXED_KEY = "test:value";
    /** What {@code getKey} returns for a key that already has the prefix: it is added again, never skipped. */
    private static final String DOUBLE_PREFIXED_KEY = "crateo:crateo:test:value";
    private static final String FOREIGN_PATTERN = "other:*";
    /** Plain keys that only a generational method may use, or that hold a glob character. */
    private static final List<String> NOT_PLAIN_KEYS = List.of(
            "crateo:test:cache:value", "crateo:cache:value", "crateo:test:cache", "crateo:test:*", "crateo:test:?",
            "crateo:test:[ab]");
    /** Patterns that reach into the generational key space. */
    private static final List<String> GENERATIONAL_PATTERNS = List.of("crateo:test:cache:*", "crateo:*:cache:*");
    private static final String MODULE_PATTERN = "crateo:test:*";
    private static final String MODULE = "test";
    private static final String GENERATIONAL_SUFFIX = "access:1";
    private static final GenerationalKey GENERATIONAL_KEY = new GenerationalKey("crateo:test:cache:access:1");
    private static final long GENERATION = 1L;
    private static final long NEGATIVE_GENERATION = -1L;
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
     * Verifies {@code getKey} puts {@code CACHE_KEY_PREFIX} in front of the key, even one that already has it.
     */
    @Test
    void getKeyAddsPrefix() {
        runner.run(context -> {
            CachingTemplateService cachingTemplateService = context.getBean(CachingTemplateService.class);
            assertThat(cachingTemplateService.getKey(UNPREFIXED_KEY)).isEqualTo(KEY).startsWith(CACHE_KEY_PREFIX);
            assertThat(cachingTemplateService.getKey(KEY)).isEqualTo(DOUBLE_PREFIXED_KEY);
        });
    }

    /**
     * Verifies {@code getKey} rejects a blank key through method validation.
     */
    @Test
    void getKeyArgumentIsValidated() {
        runner.run(context -> assertConstraintViolation(
                () -> context.getBean(CachingTemplateService.class).getKey(BLANK)));
    }

    /**
     * Verifies a key built by {@code getKey} passes the prefix constraint and reaches the implementation, which
     * reports the mocked Redis's missing answer as a miss.
     */
    @Test
    void keyFromGetKeyIsAccepted() {
        runner.run(context -> {
            CachingTemplateService cachingTemplateService = context.getBean(CachingTemplateService.class);
            String key = cachingTemplateService.getKey(UNPREFIXED_KEY);
            assertThat(cachingTemplateService.get(key, String.class, TIMEOUT)).isEmpty();
        });
    }

    /**
     * Verifies every method, sync and {@code async}, rejects a key or pattern outside {@code CACHE_KEY_PREFIX}
     * before Redis is asked.
     */
    @Test
    void keysOutsidePrefixAreRejected() {
        runner.run(context -> {
            CachingTemplateService cachingTemplateService = context.getBean(CachingTemplateService.class);
            assertConstraintViolation(() -> cachingTemplateService.set(VALUE, UNPREFIXED_KEY, TTL, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.set(true, VALUE, UNPREFIXED_KEY, TTL, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.get(UNPREFIXED_KEY, String.class, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.get(UNPREFIXED_KEY, STRING_TYPE, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.remove(UNPREFIXED_KEY, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.remove(true, UNPREFIXED_KEY, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.removeByPattern(FOREIGN_PATTERN, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.removeByPattern(true, FOREIGN_PATTERN, TIMEOUT));
            verifyNoInteractions(context.getBean(ReactiveStringRedisTemplate.class));
        });
    }

    /**
     * Verifies both {@code set} forms reject a {@code null} value, a blank key, a {@code null} or too short TTL, and
     * a {@code null} or too short timeout.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void setArgumentsAreValidated() {
        runner.run(context -> {
            CachingTemplateService cachingTemplateService = context.getBean(CachingTemplateService.class);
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
            CachingTemplateService cachingTemplateService = context.getBean(CachingTemplateService.class);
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
            CachingTemplateService cachingTemplateService = context.getBean(CachingTemplateService.class);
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
     * Verifies {@code setIfGreater} rejects a blank key or one outside {@code CACHE_KEY_PREFIX}, and a {@code null} or
     * too short TTL or timeout, before Redis is asked.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void setIfGreaterArgumentsAreValidated() {
        runner.run(context -> {
            CachingTemplateService cachingTemplateService = context.getBean(CachingTemplateService.class);
            assertConstraintViolation(() -> cachingTemplateService.setIfGreater(GENERATION, BLANK, TTL, TIMEOUT));
            assertConstraintViolation(
                    () -> cachingTemplateService.setIfGreater(GENERATION, UNPREFIXED_KEY, TTL, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.setIfGreater(GENERATION, KEY, null, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.setIfGreater(GENERATION, KEY, SHORT_TTL, TIMEOUT));
            assertConstraintViolation(() -> cachingTemplateService.setIfGreater(GENERATION, KEY, TTL, null));
            assertConstraintViolation(() -> cachingTemplateService.setIfGreater(GENERATION, KEY, TTL, SHORT_TIMEOUT));
            verifyNoInteractions(context.getBean(ReactiveStringRedisTemplate.class));
        });
    }

    /**
     * Verifies the plain methods reject a key in the generational space or with a glob character, before Redis is
     * asked.
     */
    @Test
    void plainMethodsRejectNonPlainKeys() {
        runner.run(context -> {
            CachingTemplateService cachingTemplateService = context.getBean(CachingTemplateService.class);
            for (String key : NOT_PLAIN_KEYS) {
                assertConstraintViolation(() -> cachingTemplateService.setIfGreater(GENERATION, key, TTL, TIMEOUT));
                assertConstraintViolation(() -> cachingTemplateService.set(VALUE, key, TTL, TIMEOUT));
                assertConstraintViolation(() -> cachingTemplateService.get(key, String.class, TIMEOUT));
                assertConstraintViolation(() -> cachingTemplateService.remove(key, TIMEOUT));
            }
            verifyNoInteractions(context.getBean(ReactiveStringRedisTemplate.class));
        });
    }

    /**
     * Verifies {@code removeByPattern} rejects a pattern reaching into the generational space, while a glob over
     * plain keys passes validation.
     */
    @Test
    void removeByPatternRejectsGenerationalPatterns() {
        runner.run(context -> {
            CachingTemplateService cachingTemplateService = context.getBean(CachingTemplateService.class);
            for (String pattern : GENERATIONAL_PATTERNS) {
                assertConstraintViolation(() -> cachingTemplateService.removeByPattern(pattern, TIMEOUT));
            }
            when(context.getBean(ReactiveStringRedisTemplate.class).scan(any(ScanOptions.class)))
                    .thenReturn(Flux.empty());
            assertThat(cachingTemplateService.removeByPattern(MODULE_PATTERN, TIMEOUT)).isTrue();
        });
    }

    /**
     * Verifies the context's one {@code GenerationalCachingTemplateService} is the same proxied bean, and
     * {@code getGenerationalKey} builds {@code crateo:<module>:cache:<key>}.
     */
    @Test
    void providesGenerationalService() {
        runner.run(context -> {
            GenerationalCachingTemplateService generationalCachingTemplateService =
                    context.getBean(GenerationalCachingTemplateService.class);
            assertThat(generationalCachingTemplateService).isSameAs(context.getBean(CachingTemplateService.class));
            assertThat(AopUtils.isCglibProxy(generationalCachingTemplateService)).isTrue();
            assertThat(generationalCachingTemplateService.getGenerationalKey(MODULE, GENERATIONAL_SUFFIX))
                    .isEqualTo(GENERATIONAL_KEY);
        });
    }

    /**
     * Verifies {@code getGenerationalKey} rejects a blank module or key through method validation.
     */
    @Test
    void getGenerationalKeyArgumentsAreValidated() {
        runner.run(context -> {
            GenerationalCachingTemplateService generationalCachingTemplateService =
                    context.getBean(GenerationalCachingTemplateService.class);
            assertConstraintViolation(() -> generationalCachingTemplateService.getGenerationalKey(BLANK, VALUE));
            assertConstraintViolation(() -> generationalCachingTemplateService.getGenerationalKey(MODULE, BLANK));
        });
    }

    /**
     * Verifies the generational methods reject a {@code null} key, value or type, a negative generation, and a
     * {@code null} or too short TTL or timeout, before Redis is asked.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void generationalArgumentsAreValidated() {
        runner.run(context -> {
            GenerationalCachingTemplateService generationalCachingTemplateService =
                    context.getBean(GenerationalCachingTemplateService.class);
            assertConstraintViolation(() -> generationalCachingTemplateService
                    .getWithGeneration(null, String.class, TIMEOUT));
            assertConstraintViolation(() -> generationalCachingTemplateService
                    .getWithGeneration(GENERATIONAL_KEY, (Class<String>) null, TIMEOUT));
            assertConstraintViolation(() -> generationalCachingTemplateService
                    .getWithGeneration(GENERATIONAL_KEY, STRING_TYPE, SHORT_TIMEOUT));
            assertConstraintViolation(() -> generationalCachingTemplateService
                    .setIfGeneration(null, GENERATIONAL_KEY, GENERATION, TTL, TIMEOUT));
            assertConstraintViolation(() -> generationalCachingTemplateService
                    .setIfGeneration(VALUE, null, GENERATION, TTL, TIMEOUT));
            assertConstraintViolation(() -> generationalCachingTemplateService
                    .setIfGeneration(VALUE, GENERATIONAL_KEY, NEGATIVE_GENERATION, TTL, TIMEOUT));
            assertConstraintViolation(() -> generationalCachingTemplateService
                    .setIfGeneration(true, VALUE, GENERATIONAL_KEY, GENERATION, SHORT_TTL, TIMEOUT));
            assertConstraintViolation(() -> generationalCachingTemplateService
                    .setIfGeneration(VALUE, GENERATIONAL_KEY, GENERATION, TTL, SHORT_TIMEOUT));
            assertConstraintViolation(() -> generationalCachingTemplateService.invalidate(null, TTL, TIMEOUT));
            assertConstraintViolation(() -> generationalCachingTemplateService
                    .invalidate(GENERATIONAL_KEY, SHORT_TTL, TIMEOUT));
            assertConstraintViolation(() -> generationalCachingTemplateService
                    .invalidate(GENERATIONAL_KEY, TTL, null));
            verifyNoInteractions(context.getBean(ReactiveStringRedisTemplate.class));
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
