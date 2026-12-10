package com.crateo.platform.security.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.crateo.platform.core.cache.CachingTemplateService;
import com.crateo.platform.security.authentication.AuthVersionCheck;
import com.crateo.platform.security.authorization.Authz;
import jakarta.validation.ConstraintViolationException;
import java.time.Duration;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Tests that the {@code @Validated} security beans, {@code Authz} and {@code AuthVersionCheck}, are proxied and check
 * their arguments through method validation.
 */
class MethodValidationTest {

    private static final UUID LOCATION = UUID.fromString("0190a1b2-0000-7000-8000-00000000000a");
    private static final Duration TIMEOUT = Duration.ofMillis(50);

    /** A web context, since {@code Authz} exists only in a servlet application. */
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withBean(Authz.class, Authz::new)
            .withBean(AuthVersionCheck.class,
                    () -> new AuthVersionCheck(mock(CachingTemplateService.class), true, TIMEOUT));

    /**
     * Verifies both beans are CGLIB proxies, which {@code @Validated} needs.
     */
    @Test
    void beansAreProxiedForMethodValidation() {
        runner.run(context -> {
            assertThat(AopUtils.isCglibProxy(context.getBean(Authz.class))).isTrue();
            assertThat(AopUtils.isCglibProxy(context.getBean(AuthVersionCheck.class))).isTrue();
        });
    }

    /**
     * Verifies every {@code Authz} check rejects a {@code null} permission through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void authzArgumentsAreValidated() {
        runner.run(context -> {
            Authz authz = context.getBean(Authz.class);
            assertConstraintViolation(() -> authz.can(null));
            assertConstraintViolation(() -> authz.can(null, LOCATION));
            assertConstraintViolation(() -> authz.locations(null));
        });
    }

    /**
     * Verifies {@code requireCurrent} rejects a {@code null} principal through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void authVersionCheckArgumentsAreValidated() {
        runner.run(context -> {
            AuthVersionCheck authVersionCheck = context.getBean(AuthVersionCheck.class);
            assertConstraintViolation(() -> authVersionCheck.requireCurrent(null));
        });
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
