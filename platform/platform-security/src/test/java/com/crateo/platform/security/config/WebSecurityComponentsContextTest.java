package com.crateo.platform.security.config;

import static com.crateo.platform.security.SecurityConstants.AUTHZ_BEAN;
import static com.crateo.platform.security.SecurityConstants.HANDLER_EXCEPTION_RESOLVER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.crateo.platform.core.actor.CurrentActor;
import com.crateo.platform.security.actor.SecurityCurrentActor;
import com.crateo.platform.security.authentication.AuthVersionCheck;
import com.crateo.platform.security.authentication.CrateoJwtConverter;
import com.crateo.platform.security.authorization.Authz;
import com.crateo.platform.security.web.SecurityFailureResponder;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Tests that the security components registered with {@code @Component} ({@code CrateoJwtConverter},
 * {@code SecurityFailureResponder}, {@code Authz}, {@code SecurityCurrentActor}) exist only in a servlet web
 * application: there they are built on their collaborators, and anywhere else (a batch job, a non-web test context)
 * they are skipped, so they neither demand MVC's exception resolver nor replace the outbox's default actor.
 */
class WebSecurityComponentsContextTest {

    private static final Class<?>[] COMPONENTS = {
            CrateoJwtConverter.class, SecurityFailureResponder.class, Authz.class, SecurityCurrentActor.class};

    /**
     * Verifies a servlet web application gets every component, {@code Authz} under {@code AUTHZ_BEAN} for
     * {@code @PreAuthorize} expressions, and {@code SecurityCurrentActor} as the {@code CurrentActor}.
     */
    @Test
    void servletApplicationGetsComponents() {
        new WebApplicationContextRunner()
                .withBean(AuthVersionCheck.class, () -> mock(AuthVersionCheck.class))
                .withBean(HANDLER_EXCEPTION_RESOLVER, HandlerExceptionResolver.class,
                        () -> mock(HandlerExceptionResolver.class))
                .withUserConfiguration(COMPONENTS)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    for (Class<?> component : COMPONENTS) {
                        assertThat(context).hasSingleBean(component);
                    }
                    assertThat(context.getBean(AUTHZ_BEAN)).isInstanceOf(Authz.class);
                    assertThat(context.getBean(CurrentActor.class)).isInstanceOf(SecurityCurrentActor.class);
                });
    }

    /**
     * Verifies a non-web application gets none of the components, and starts without their collaborators.
     */
    @Test
    void nonWebApplicationSkipsComponents() {
        new ApplicationContextRunner()
                .withUserConfiguration(COMPONENTS)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    for (Class<?> component : COMPONENTS) {
                        assertThat(context).doesNotHaveBean(component);
                    }
                });
    }
}
