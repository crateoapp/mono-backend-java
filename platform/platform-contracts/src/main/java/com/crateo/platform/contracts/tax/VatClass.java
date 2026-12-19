package com.crateo.platform.contracts.tax;

import static com.crateo.platform.contracts.tax.TaxConstants.NO_VAT_BASIS_POINTS;
import static com.crateo.platform.contracts.tax.TaxConstants.STANDARD_VAT_BASIS_POINTS;

/**
 * How VAT applies to a product: the standard 7.5%, zero-rated, or exempt. Shared by every module that prices a
 * product, so the rate is defined once.
 */
public enum VatClass {

    /** Charged at the standard rate, 7.5%. */
    STANDARD(STANDARD_VAT_BASIS_POINTS),

    /** Charged at 0%; the sale is still a VAT-able supply. */
    ZERO_RATED(NO_VAT_BASIS_POINTS),

    /** Outside VAT. */
    EXEMPT(NO_VAT_BASIS_POINTS);

    private final int rateBasisPoints;

    /**
     * Creates a class with its rate.
     *
     * @param rateBasisPoints the rate in basis points
     */
    VatClass(int rateBasisPoints) {
        this.rateBasisPoints = rateBasisPoints;
    }

    /**
     * Returns the rate VAT is charged at.
     *
     * @return the rate in basis points: {@code 750} for {@code STANDARD}, otherwise {@code 0}
     */
    public int rateBasisPoints() {
        return rateBasisPoints;
    }
}
