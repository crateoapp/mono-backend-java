package com.crateo.ai.core;

/**
 * Constants private to the AI module. Names carry the {@code AI_} prefix so they never clash with
 * another module's or the platform's when statically imported.
 */
public final class AiConstants {

    /* ---------- Persistence wiring ---------- */
    public static final String AI_MODULE = "ai";
    public static final String AI_CORE_PACKAGE = "com.crateo.ai.core";
    public static final String AI_DATA_SOURCE = "aiDataSource";
    public static final String AI_LIQUIBASE = "aiLiquibase";
    public static final String AI_ENTITY_MANAGER_FACTORY = "aiEntityManagerFactory";
    public static final String AI_TRANSACTION_MANAGER = "aiTransactionManager";

    /**
     * Not instantiable.
     */
    private AiConstants() {
    }
}
