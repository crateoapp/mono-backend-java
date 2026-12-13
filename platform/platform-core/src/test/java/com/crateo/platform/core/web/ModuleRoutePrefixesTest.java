package com.crateo.platform.core.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

/**
 * Tests {@code ModuleRoutePrefixes} in a real Spring MVC context: a controller in a module's base package is served
 * only under that module's prefix, and a controller outside it keeps its own path.
 */
class ModuleRoutePrefixesTest {

    private static final String MODULE = "probe";
    private static final String OWN_PACKAGE = "com.crateo.platform.core.web";
    private static final String OTHER_PACKAGE = "com.crateo.platform.core.web.elsewhere";
    private static final String PING_PATH = "/api/v1/ping";
    private static final String PREFIXED_PING_PATH = "/probe/api/v1/ping";
    private static final String PONG = "pong";

    /**
     * Verifies a controller in the prefix's base package is served under the prefix and no longer at its own path.
     *
     * @throws Exception when a request fails
     */
    @Test
    void controllerInPackageGetsPrefix() throws Exception {
        try (AnnotationConfigWebApplicationContext context = context(OwnPackagePrefix.class)) {
            MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();

            mvc.perform(get(PREFIXED_PING_PATH)).andExpect(status().isOk()).andExpect(content().string(PONG));
            mvc.perform(get(PING_PATH)).andExpect(status().isNotFound());
        }
    }

    /**
     * Verifies a controller outside every prefix's base package keeps its own path.
     *
     * @throws Exception when a request fails
     */
    @Test
    void controllerOutsidePackageKeepsPath() throws Exception {
        try (AnnotationConfigWebApplicationContext context = context(OtherPackagePrefix.class)) {
            MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();

            mvc.perform(get(PING_PATH)).andExpect(status().isOk());
            mvc.perform(get(PREFIXED_PING_PATH)).andExpect(status().isNotFound());
        }
    }

    /**
     * Starts a web context with Spring MVC, {@code ModuleRoutePrefixes}, the probe controller and {@code prefixConfig}.
     *
     * @param prefixConfig the configuration declaring the {@code ModuleRoutePrefix}
     * @return the started context
     */
    private static AnnotationConfigWebApplicationContext context(Class<?> prefixConfig) {
        AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(WebConfig.class, prefixConfig);
        context.refresh();
        return context;
    }

    /**
     * Spring MVC with the prefix configuration and the probe controller.
     */
    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @Import({ModuleRoutePrefixes.class, ProbeController.class})
    static class WebConfig {
    }

    /**
     * Declares a prefix whose base package holds the probe controller.
     */
    @Configuration(proxyBeanMethods = false)
    static class OwnPackagePrefix {

        /**
         * Returns the probe module's prefix over this package.
         *
         * @return the prefix
         */
        @Bean
        ModuleRoutePrefix probeRoutePrefix() {
            return new ModuleRoutePrefix(MODULE, OWN_PACKAGE);
        }
    }

    /**
     * Declares a prefix whose base package holds no controller.
     */
    @Configuration(proxyBeanMethods = false)
    static class OtherPackagePrefix {

        /**
         * Returns the probe module's prefix over another package.
         *
         * @return the prefix
         */
        @Bean
        ModuleRoutePrefix probeRoutePrefix() {
            return new ModuleRoutePrefix(MODULE, OTHER_PACKAGE);
        }
    }

    /**
     * A test-only endpoint.
     */
    @RestController
    static class ProbeController {

        /**
         * Answers with a fixed reply.
         *
         * @return a fixed reply
         */
        @GetMapping(PING_PATH)
        String ping() {
            return PONG;
        }
    }
}
