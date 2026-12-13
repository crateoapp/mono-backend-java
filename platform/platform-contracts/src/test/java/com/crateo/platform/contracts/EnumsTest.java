package com.crateo.platform.contracts;

import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.page.SortDirection;
import org.junit.jupiter.api.Test;

/**
 * Tests {@code Enums.nameOrNull}: a constant gives its name, a missing one gives {@code null}.
 */
class EnumsTest {

    /**
     * Verifies a constant gives its name.
     */
    @Test
    void nameOrNullGivesName() {
        assertThat(Enums.nameOrNull(SortDirection.ASC)).isEqualTo(SortDirection.ASC.name());
    }

    /**
     * Verifies {@code null} gives {@code null}.
     */
    @Test
    void nameOrNullKeepsNull() {
        assertThat(Enums.nameOrNull(null)).isNull();
    }
}
