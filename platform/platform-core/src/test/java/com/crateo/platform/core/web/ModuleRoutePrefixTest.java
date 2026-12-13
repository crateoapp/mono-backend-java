package com.crateo.platform.core.web;

import static com.crateo.platform.contracts.Constants.FIELD_MODULE;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.core.web.RouteConstants.FIELD_BASE_PACKAGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.error.CrateoException;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ModuleRoutePrefix}: the checks its constructor makes and the prefix it builds.
 */
class ModuleRoutePrefixTest {

    private static final String MODULE = "auth";
    private static final String BASE_PACKAGE = "com.crateo.auth.core";
    private static final String PREFIX = "/auth";
    private static final String BLANK = " ";

    /**
     * Verifies a blank module or base package is refused.
     */
    @Test
    void refusesBlankParts() {
        assertThatThrownBy(() -> new ModuleRoutePrefix(BLANK, BASE_PACKAGE))
                .isInstanceOf(CrateoException.class)
                .hasMessage(String.format(MSG_BLANK, FIELD_MODULE));
        assertThatThrownBy(() -> new ModuleRoutePrefix(MODULE, BLANK))
                .isInstanceOf(CrateoException.class)
                .hasMessage(String.format(MSG_BLANK, FIELD_BASE_PACKAGE));
    }

    /**
     * Verifies the prefix is the module name as a leading path segment.
     */
    @Test
    void prefixIsModuleSegment() {
        assertThat(new ModuleRoutePrefix(MODULE, BASE_PACKAGE).prefix()).isEqualTo(PREFIX);
    }
}
