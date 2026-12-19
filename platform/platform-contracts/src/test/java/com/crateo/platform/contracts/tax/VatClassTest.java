package com.crateo.platform.contracts.tax;

import static com.crateo.platform.contracts.tax.TaxConstants.NO_VAT_BASIS_POINTS;
import static com.crateo.platform.contracts.tax.TaxConstants.STANDARD_VAT_BASIS_POINTS;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code VatClass}: the rate each class carries.
 */
class VatClassTest {

    /**
     * Verifies {@code STANDARD} carries the standard rate and the other classes carry none.
     */
    @Test
    void carriesItsRate() {
        assertThat(VatClass.STANDARD.rateBasisPoints()).isEqualTo(STANDARD_VAT_BASIS_POINTS);
        assertThat(VatClass.ZERO_RATED.rateBasisPoints()).isEqualTo(NO_VAT_BASIS_POINTS);
        assertThat(VatClass.EXEMPT.rateBasisPoints()).isEqualTo(NO_VAT_BASIS_POINTS);
    }
}
