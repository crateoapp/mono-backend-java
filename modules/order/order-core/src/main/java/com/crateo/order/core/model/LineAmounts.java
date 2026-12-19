package com.crateo.order.core.model;

/**
 * What a purchase order line costs, in kobo.
 *
 * @param baseQuantity the quantity in base units
 * @param netMinor     quantity times unit cost, VAT excluded
 * @param vatMinor     VAT on {@code netMinor}, rounded half-even to the kobo
 */
public record LineAmounts(long baseQuantity, long netMinor, long vatMinor) {

    /**
     * Returns the line's total.
     *
     * @return {@code netMinor} plus {@code vatMinor}
     */
    public long totalMinor() {
        return Math.addExact(netMinor, vatMinor);
    }
}
