package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MAX_POOL_SIZE;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MIN_IDLE;
import static com.crateo.platform.core.persistence.PersistenceConstants.MASKED_SECRET;
import static com.crateo.platform.core.persistence.PersistenceConstants.MODULE_DB_TO_STRING_FORMAT;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.ALPHA_PASSWORD;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.ALPHA_SCHEMA;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.ALPHA_USER;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.moduleSettings;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ModuleDatabaseProperties}: the password never appears in its text form.
 */
class ModuleDatabasePropertiesTest {

    /**
     * Verifies {@code toString} shows every setting except the password, which is replaced by
     * {@code MASKED_SECRET}.
     */
    @Test
    void toStringMasksPassword() {
        String text = moduleSettings(ALPHA_SCHEMA, ALPHA_USER, ALPHA_PASSWORD).toString();

        assertThat(text)
                .isEqualTo(String.format(MODULE_DB_TO_STRING_FORMAT, ALPHA_SCHEMA, ALPHA_USER, MASKED_SECRET,
                        Integer.parseInt(DEFAULT_MAX_POOL_SIZE), Integer.parseInt(DEFAULT_MIN_IDLE)))
                .doesNotContain(ALPHA_PASSWORD);
    }
}
