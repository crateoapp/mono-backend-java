package com.crateo.platform.core.web;

import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Serves each module's controllers under its {@code ModuleRoutePrefix}, so the monolith's routes match a split-out
 * module's context path.
 */
@Configuration(proxyBeanMethods = false)
public class ModuleRoutePrefixes implements WebMvcConfigurer {

    private final List<ModuleRoutePrefix> moduleRoutePrefixList;

    /**
     * Creates the configuration.
     *
     * @param moduleRoutePrefixList every module's prefix
     */
    public ModuleRoutePrefixes(List<ModuleRoutePrefix> moduleRoutePrefixList) {
        this.moduleRoutePrefixList = moduleRoutePrefixList;
    }

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        moduleRoutePrefixList.forEach(moduleRoutePrefix -> configurer.addPathPrefix(moduleRoutePrefix.prefix(),
                HandlerTypePredicate.forBasePackage(moduleRoutePrefix.basePackage())));
    }
}
