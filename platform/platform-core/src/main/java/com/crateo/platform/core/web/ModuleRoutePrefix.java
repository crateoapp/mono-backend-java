package com.crateo.platform.core.web;

import static com.crateo.platform.contracts.Constants.FIELD_MODULE;
import static com.crateo.platform.core.web.RouteConstants.FIELD_BASE_PACKAGE;
import static com.crateo.platform.core.web.RouteConstants.ROUTE_PREFIX_FORMAT;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.NotBlank;

/**
 * A module's route prefix: every controller under {@code basePackage} is served under {@code /<module>}, as a
 * split-out module's context path would. Each module declares one as a bean.
 *
 * @param module      the module, e.g. {@code auth}
 * @param basePackage the module's controllers' base package, e.g. {@code com.crateo.auth.core}
 */
public record ModuleRoutePrefix(@NotBlank String module, @NotBlank String basePackage) {

    /**
     * Checks every part, since Bean Validation doesn't run when a record is built.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a part
     *                                                             is blank
     */
    public ModuleRoutePrefix {
        Guards.requireNotBlank(module, FIELD_MODULE);
        Guards.requireNotBlank(basePackage, FIELD_BASE_PACKAGE);
    }

    /**
     * Returns the path prefix.
     *
     * @return {@code /<module>}
     */
    public String prefix() {
        return String.format(ROUTE_PREFIX_FORMAT, module);
    }
}
