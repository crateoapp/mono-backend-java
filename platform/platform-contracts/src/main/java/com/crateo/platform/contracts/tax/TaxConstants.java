package com.crateo.platform.contracts.tax;

/**
 * Constants of Nigerian VAT as the platform applies it.
 */
public final class TaxConstants {

    /** The standard VAT rate, 7.5%, in basis points (hundredths of a percent). */
    public static final int STANDARD_VAT_BASIS_POINTS = 750;
    /** The rate of zero-rated and exempt lines. */
    public static final int NO_VAT_BASIS_POINTS = 0;
    /** Basis points in one whole (100%), the divisor that turns a rate into a fraction. */
    public static final int BASIS_POINTS_PER_WHOLE = 10_000;

    /**
     * Not instantiable.
     */
    private TaxConstants() {
    }
}
