package com.crateo.auth.core.constant;

/**
 * Constants shared across the auth module: its persistence wiring (names prefixed {@code AUTH_} so they never clash
 * with another module's or the platform's when statically imported), its settings prefix, and the columns several auth
 * tables share. Columns every module's tables share are in {@code PersistenceConstants}, {@code SHA_256} in the
 * contracts' {@code Constants}. Feature constants live next to their feature, e.g. {@code TokenConstants}; queries
 * are written in full on their repository methods.
 */
public final class AuthConstants {

    /** Prefix of the auth module's settings, bound to {@code AuthProperties}. */
    public static final String AUTH_PROPERTIES_PREFIX = "crateo.auth";
    public static final String MSG_NO_SHA_256 = "Message digest SHA-256 is not available";

    /* ---------- Persistence wiring ---------- */
    public static final String AUTH_MODULE = "auth";
    public static final String AUTH_CORE_PACKAGE = "com.crateo.auth.core";
    public static final String AUTH_DATA_SOURCE = "authDataSource";
    public static final String AUTH_LIQUIBASE = "authLiquibase";
    public static final String AUTH_ENTITY_MANAGER_FACTORY = "authEntityManagerFactory";
    public static final String AUTH_TRANSACTION_MANAGER = "authTransactionManager";
    public static final String AUTH_OUTBOX_WRITER = "authOutboxWriter";
    public static final String AUTH_COMMAND_IDEMPOTENCY = "authCommandIdempotency";

    /* ---------- Columns shared by several auth tables ---------- */
    public static final String COLUMN_USER_ID = "user_id";

    /**
     * Not instantiable.
     */
    private AuthConstants() {
    }
}
