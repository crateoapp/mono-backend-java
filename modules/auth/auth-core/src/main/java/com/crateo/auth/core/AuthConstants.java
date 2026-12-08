package com.crateo.auth.core;

/**
 * Constants private to the auth module. Names carry the {@code AUTH_} prefix so they never clash with
 * another module's or the platform's when statically imported.
 */
public final class AuthConstants {

    /* ---------- Persistence wiring ---------- */
    public static final String AUTH_MODULE = "auth";
    public static final String AUTH_CORE_PACKAGE = "com.crateo.auth.core";
    public static final String AUTH_DATA_SOURCE = "authDataSource";
    public static final String AUTH_LIQUIBASE = "authLiquibase";
    public static final String AUTH_ENTITY_MANAGER_FACTORY = "authEntityManagerFactory";
    public static final String AUTH_TRANSACTION_MANAGER = "authTransactionManager";
    public static final String AUTH_OUTBOX_WRITER = "authOutboxWriter";
    public static final String AUTH_COMMAND_IDEMPOTENCY = "authCommandIdempotency";

    /**
     * Not instantiable.
     */
    private AuthConstants() {
    }
}
