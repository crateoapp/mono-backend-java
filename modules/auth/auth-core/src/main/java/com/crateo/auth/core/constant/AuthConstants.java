package com.crateo.auth.core.constant;

/**
 * Constants shared across the auth module: its persistence wiring (names prefixed {@code AUTH_} so they never clash
 * with another module's or the platform's when statically imported), its settings prefix, and the columns and query
 * parameters several auth tables and repositories share. Feature constants live next to their feature, e.g.
 * {@code TokenConstants}.
 */
public final class AuthConstants {

    /** Prefix of the auth module's settings, bound to {@code AuthProperties}. */
    public static final String AUTH_PROPERTIES_PREFIX = "crateo.auth";
    /** Digest used for refresh-token and rate-limit key hashes. */
    public static final String SHA_256 = "SHA-256";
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
    public static final String COLUMN_ID = "id";
    public static final String COLUMN_BUSINESS_ID = "business_id";
    public static final String COLUMN_USER_ID = "user_id";
    public static final String COLUMN_CREATED_AT = "created_at";
    public static final String COLUMN_UPDATED_AT = "updated_at";
    public static final String COLUMN_VERSION = "version";
    /** Length of a {@code VARCHAR(64)} enum-name column such as {@code status} or {@code role}. */
    public static final int ENUM_COLUMN_LENGTH = 64;

    /* ---------- Query parameters shared by several auth repositories ---------- */
    public static final String PARAM_NOW = "now";
    public static final String PARAM_LIMIT = "limit";

    /**
     * Not instantiable.
     */
    private AuthConstants() {
    }
}
