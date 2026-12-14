package com.crateo.inventory.core.enums;

/**
 * How VAT applies to a product's sales: the standard 7.5%, zero-rated, or exempt.
 */
public enum VatClass {

    /** Charged at the standard rate, 7.5%. */
    STANDARD,

    /** Charged at 0%; the sale is still a VAT-able supply. */
    ZERO_RATED,

    /** Outside VAT. */
    EXEMPT
}
