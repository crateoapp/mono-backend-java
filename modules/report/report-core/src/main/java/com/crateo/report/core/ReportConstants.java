package com.crateo.report.core;

/**
 * Constants private to the report module. Names carry the {@code REPORT_} prefix so they never clash with
 * another module's or the platform's when statically imported.
 */
public final class ReportConstants {

    /* ---------- Persistence wiring ---------- */
    public static final String REPORT_MODULE = "report";
    public static final String REPORT_CORE_PACKAGE = "com.crateo.report.core";
    public static final String REPORT_DATA_SOURCE = "reportDataSource";
    public static final String REPORT_LIQUIBASE = "reportLiquibase";
    public static final String REPORT_ENTITY_MANAGER_FACTORY = "reportEntityManagerFactory";
    public static final String REPORT_TRANSACTION_MANAGER = "reportTransactionManager";
    public static final String REPORT_PROCESSED_EVENTS = "reportProcessedEvents";

    /**
     * Not instantiable.
     */
    private ReportConstants() {
    }
}
