package com.crateo.platform.core.persistence;

import static com.crateo.platform.contracts.Constants.FIELD_MODULE;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.core.persistence.PersistenceConstants.DB_PROPERTIES_PREFIX;
import static com.crateo.platform.core.persistence.PersistenceConstants.MSG_MISSING_MODULE_DB;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.ALPHA;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.ALPHA_SCHEMA;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.UNKNOWN_MODULE;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.properties;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code CrateoDatabaseProperties.module}: lookup by name, and the two documented failures.
 */
class CrateoDatabasePropertiesTest {

    private final CrateoDatabaseProperties properties = properties();

    /**
     * Verifies {@code module} returns the settings bound for a configured module.
     */
    @Test
    void moduleReturnsConfiguredSettings() {
        assertThat(properties.module(ALPHA).schema()).isEqualTo(ALPHA_SCHEMA);
    }

    /**
     * Verifies {@code module} rejects a blank name with {@code COMMON_VALIDATION_FAILED} and {@code MSG_BLANK}.
     *
     * @param module the blank module name
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = PersistenceTestFixtures.BLANK)
    void moduleRejectsBlankName(String module) {
        assertThatThrownBy(() -> properties.module(module))
                .isInstanceOf(CrateoException.class)
                .hasMessage(String.format(MSG_BLANK, FIELD_MODULE))
                .extracting(e -> ((CrateoException) e).errorCode())
                .isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }

    /**
     * Verifies {@code module} fails with {@code IllegalStateException} and {@code MSG_MISSING_MODULE_DB}, naming
     * the missing property, when the module has no settings.
     */
    @Test
    void moduleRejectsUnconfiguredModule() {
        assertThatThrownBy(() -> properties.module(UNKNOWN_MODULE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_MISSING_MODULE_DB, UNKNOWN_MODULE, DB_PROPERTIES_PREFIX,
                        UNKNOWN_MODULE));
    }
}
