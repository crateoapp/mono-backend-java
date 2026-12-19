package com.crateo.order.core.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.order.core.controller.PurchaseOrderController;
import com.crateo.platform.core.web.ModuleRoutePrefix;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code OrderConfiguration}.
 */
class OrderConfigurationTest {

    private static final String ORDER_ROUTE_PREFIX = "/order";

    /**
     * Verifies OrderModule's controllers are served under {@code /order}.
     */
    @Test
    void routePrefixCoversControllers() {
        ModuleRoutePrefix moduleRoutePrefix = new OrderConfiguration().orderRoutePrefix();

        assertThat(moduleRoutePrefix.prefix()).isEqualTo(ORDER_ROUTE_PREFIX);
        assertThat(PurchaseOrderController.class.getPackageName()).startsWith(moduleRoutePrefix.basePackage());
    }
}
