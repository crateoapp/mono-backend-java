package com.crateo.platform.contracts.security;

/**
 * The five built-in roles of the MVP (PRD §5). A user holds one role per location, or one for every location, in the
 * access token's {@code acl} claim; custom roles come in v1. What each role may do is decided by
 * {@code platform-security}, never by the modules.
 */
public enum Role {

    /** Runs the business: settings, users, roles, and every action at every location. */
    OWNER,

    /** Runs the assigned locations: stock, purchasing, sales and payments there. */
    MANAGER,

    /** Sells at the assigned locations: customers, sales orders, invoices and payments there. */
    SALES,

    /** Buys stock: suppliers and purchase orders, receiving at the assigned locations; sees stock everywhere. */
    PROCUREMENT,

    /** Keeps the books: invoices, payments, voids, reversals and reports, at every location. */
    ACCOUNTANT,
}
