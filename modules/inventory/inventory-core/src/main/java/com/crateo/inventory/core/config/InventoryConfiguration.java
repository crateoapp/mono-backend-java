package com.crateo.inventory.core.config;

import static com.crateo.inventory.core.constant.InventoryConstants.INVENTORY_CORE_PACKAGE;
import static com.crateo.inventory.core.constant.InventoryConstants.INVENTORY_MODULE;

import com.crateo.platform.core.web.ModuleRoutePrefix;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires InventoryModule's route prefix.
 */
@Configuration(proxyBeanMethods = false)
public class InventoryConfiguration {

    /**
     * Serves InventoryModule's controllers under {@code /inventory}.
     *
     * @return the route prefix
     */
    @Bean
    ModuleRoutePrefix inventoryRoutePrefix() {
        return new ModuleRoutePrefix(INVENTORY_MODULE, INVENTORY_CORE_PACKAGE);
    }
}
