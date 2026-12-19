package com.crateo.order.core.config;

import static com.crateo.order.api.OrderApiConstants.ORDER_MODULE;
import static com.crateo.order.core.constant.OrderConstants.ORDER_CORE_PACKAGE;

import com.crateo.platform.core.web.ModuleRoutePrefix;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires OrderModule's route prefix.
 */
@Configuration(proxyBeanMethods = false)
public class OrderConfiguration {

    /**
     * Serves OrderModule's controllers under {@code /order}.
     *
     * @return the route prefix
     */
    @Bean
    ModuleRoutePrefix orderRoutePrefix() {
        return new ModuleRoutePrefix(ORDER_MODULE, ORDER_CORE_PACKAGE);
    }
}
