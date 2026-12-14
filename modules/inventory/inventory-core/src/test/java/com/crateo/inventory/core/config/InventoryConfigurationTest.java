package com.crateo.inventory.core.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.controller.LocationController;
import com.crateo.platform.core.web.ModuleRoutePrefix;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code InventoryConfiguration}.
 */
class InventoryConfigurationTest {

    private static final String INVENTORY_ROUTE_PREFIX = "/inventory";

    /**
     * Verifies InventoryModule's controllers are served under {@code /inventory}.
     */
    @Test
    void routePrefixCoversControllers() {
        ModuleRoutePrefix moduleRoutePrefix = new InventoryConfiguration().inventoryRoutePrefix();

        assertThat(moduleRoutePrefix.prefix()).isEqualTo(INVENTORY_ROUTE_PREFIX);
        assertThat(LocationController.class.getPackageName()).startsWith(moduleRoutePrefix.basePackage());
    }
}
