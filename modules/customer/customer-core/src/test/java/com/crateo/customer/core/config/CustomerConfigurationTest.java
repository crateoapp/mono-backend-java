package com.crateo.customer.core.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.customer.core.controller.BusinessController;
import com.crateo.platform.core.web.ModuleRoutePrefix;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code CustomerConfiguration}.
 */
class CustomerConfigurationTest {

    private static final String CUSTOMER_ROUTE_PREFIX = "/customer";

    /**
     * Verifies CustomerModule's controllers are served under {@code /customer}.
     */
    @Test
    void routePrefixCoversControllers() {
        ModuleRoutePrefix moduleRoutePrefix = new CustomerConfiguration().customerRoutePrefix();

        assertThat(moduleRoutePrefix.prefix()).isEqualTo(CUSTOMER_ROUTE_PREFIX);
        assertThat(BusinessController.class.getPackageName()).startsWith(moduleRoutePrefix.basePackage());
    }
}
