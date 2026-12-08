package com.crateo.platform.contracts.security;

/**
 * The shared permission vocabulary (PRD §5, design doc §8): every action a role may or may not take. Modules check
 * these through {@code platform-security}'s {@code authz} bean, e.g.
 * {@code @PreAuthorize("@authz.can('STOCK_ADJUST', #cmd.locationId())")}, and never define role logic of their own.
 * Which {@code Role} holds which permission, and at which locations, is decided in {@code platform-security}.
 */
public enum Permission {

    /** Change business settings, invite and deactivate users, assign roles. */
    BUSINESS_MANAGE,

    /** Create and edit locations. */
    LOCATION_MANAGE,

    /** See products and their selling prices. */
    PRODUCT_VIEW,

    /** Create and edit products and prices. */
    PRODUCT_EDIT,

    /** See cost prices and stock value. */
    COST_VIEW,

    /** See stock on hand. */
    STOCK_VIEW,

    /** Receive stock into a location. */
    STOCK_RECEIVE,

    /** Transfer stock between locations. */
    STOCK_TRANSFER,

    /** Adjust or write off stock up to the business's approval threshold. */
    STOCK_ADJUST,

    /** Approve adjustments and write-offs above the business's approval threshold. */
    STOCK_ADJUST_APPROVE,

    /** See suppliers and purchase orders. */
    PURCHASE_VIEW,

    /** Create suppliers, and create and send purchase orders. */
    PURCHASE_EDIT,

    /** See customers. */
    CUSTOMER_VIEW,

    /** Create and edit customers. */
    CUSTOMER_EDIT,

    /** See sales orders and invoices. */
    SALES_VIEW,

    /** Create sales orders and issue invoices. */
    SALES_ISSUE,

    /** Void an issued invoice. */
    INVOICE_VOID,

    /** Record customer payments. */
    PAYMENT_RECORD,

    /** Reverse a recorded payment. */
    PAYMENT_REVERSE,

    /** See sales reports for everyone's sales. */
    REPORT_SALES,

    /** See sales reports for the user's own sales only. */
    REPORT_OWN_SALES,

    /** See stock reports. */
    REPORT_STOCK,

    /** See purchasing reports. */
    REPORT_PURCHASE,

    /** See the audit and stock movement log. */
    AUDIT_VIEW
}
