package com.crateo.customer.core.config;

import static com.crateo.customer.api.CustomerApiConstants.CUSTOMER_MODULE;
import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_CORE_PACKAGE;

import com.crateo.platform.core.web.ModuleRoutePrefix;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires CustomerModule's route prefix.
 */
@Configuration(proxyBeanMethods = false)
public class CustomerConfiguration {

    /**
     * Serves CustomerModule's controllers under {@code /customer}.
     *
     * @return the route prefix
     */
    @Bean
    ModuleRoutePrefix customerRoutePrefix() {
        return new ModuleRoutePrefix(CUSTOMER_MODULE, CUSTOMER_CORE_PACKAGE);
    }
}
