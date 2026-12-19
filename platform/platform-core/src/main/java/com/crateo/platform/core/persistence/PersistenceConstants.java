package com.crateo.platform.core.persistence;

import java.util.UUID;

/**
 * Constants for per-module persistence: the {@code crateo.db} settings and their limits, the JDBC, pool, Liquibase
 * and Hibernate settings each module's wiring uses, ID cursors, the columns and field names every module's tables
 * share, and the module transaction messages.
 */
public final class PersistenceConstants {

    /* ---------- Database settings (crateo.db.*) ---------- */
    public static final String DB_PROPERTIES_PREFIX = "crateo.db";
    public static final int MIN_PORT = 1;
    public static final int MAX_PORT = 65_535;
    /** Design doc §5: pools stay small (3–10) so nine pools fit the cluster's connection limit. */
    public static final int MIN_POOL_SIZE = 1;
    public static final int MAX_POOL_SIZE = 10;
    public static final int MIN_IDLE_CONNECTIONS = 0;
    /** {@code @DefaultValue} takes text, so the defaults are kept as strings. */
    public static final String DEFAULT_MAX_POOL_SIZE = "5";
    public static final String DEFAULT_MIN_IDLE = "1";
    public static final String DEFAULT_CONNECTION_TIMEOUT = "5s";
    public static final String DEFAULT_IDLE_TIMEOUT = "10m";
    public static final String DEFAULT_MAX_LIFETIME = "30m";
    public static final String DEFAULT_LEAK_DETECTION_THRESHOLD = "0s";
    public static final String MASKED_SECRET = "****";
    public static final String MODULE_DB_TO_STRING_FORMAT =
            "ModuleDatabaseProperties[schema=%s, username=%s, password=%s, maxPoolSize=%d, minIdle=%d]";

    /* ---------- Per-module persistence ---------- */
    public static final String JDBC_URL_FORMAT = "jdbc:mysql://%s:%d/%s";
    public static final String JDBC_URL_WITH_PARAMETERS_FORMAT = "%s?%s";
    public static final String POOL_NAME_FORMAT = "crateo-%s";
    /** Design doc §5: READ COMMITTED avoids MySQL's default gap locks, which deadlock under concurrent inserts. */
    public static final String TRANSACTION_ISOLATION = "TRANSACTION_READ_COMMITTED";
    public static final String CHANGELOG_PATH_FORMAT = "classpath:db/changelog/%s/db.changelog-master.yaml";
    public static final String HIBERNATE_SCHEMA_ACTION_NONE = "none";
    /** Checks mapped tables and columns against the migrated schema at startup; never changes the schema. */
    public static final String HIBERNATE_SCHEMA_ACTION_VALIDATE = "validate";
    public static final String UTC = "UTC";
    public static final int JDBC_BATCH_SIZE = 50;
    /** Length of a UUID stored as {@code BINARY(16)}. */
    public static final int UUID_BYTES = 16;

    /* ---------- ID cursors ---------- */
    /** The entity attribute every ID-paged list sorts by. */
    public static final String ID_ATTRIBUTE = "id";
    /** The entity attribute a list's active/inactive filter matches. */
    public static final String ACTIVE_ATTRIBUTE = "active";
    /** First byte of an ID cursor, recording the direction it was read in. */
    public static final byte ASC_CURSOR_CODE = 0;
    public static final byte DESC_CURSOR_CODE = 1;
    /** Bytes in an ID cursor: the direction byte, then the ID. */
    public static final int ID_CURSOR_BYTES = 1 + UUID_BYTES;
    /** Below every UUIDv7 as {@code BINARY(16)} compares, so it bounds the first page from below. */
    public static final UUID LOWEST_ID = new UUID(0L, 0L);
    /** Above every UUIDv7 as {@code BINARY(16)} compares, so it bounds the first page from above. */
    public static final UUID HIGHEST_ID = new UUID(-1L, -1L);

    /* ---------- Columns shared by every module's tables ---------- */
    public static final String COLUMN_ID = "id";
    /** The tenant column, first in every tenant table's composite indexes. */
    public static final String COLUMN_BUSINESS_ID = "business_id";
    /** The user who created the row, so every create is attributable. */
    public static final String COLUMN_CREATED_BY = "created_by";
    public static final String COLUMN_CREATED_AT = "created_at";
    public static final String COLUMN_UPDATED_AT = "updated_at";
    /** The user who last changed the row, so every update is attributable. */
    public static final String COLUMN_UPDATED_BY = "updated_by";
    /** The optimistic-lock column, mapped by {@code @Version}. */
    public static final String COLUMN_VERSION = "version";
    public static final String COLUMN_NAME = "name";
    public static final String ATTRIBUTE_NAME = "name";
    /** Whether the row is in use; rows are deactivated rather than deleted. */
    public static final String COLUMN_ACTIVE = "active";
    /** An ISO 4217 code, the currency of the row's amounts. */
    public static final String COLUMN_CURRENCY = "currency";
    /** Length of a {@code VARCHAR(64)} column holding an enum's name, e.g. a status or a type. */
    public static final int ENUM_COLUMN_LENGTH = 64;
    public static final String COLUMN_USER_ID = "user_id";
    /** SHA-256 of a one-time token; the token itself is never stored. */
    public static final String COLUMN_TOKEN_HASH = "token_hash";
    public static final String COLUMN_EXPIRES_AT = "expires_at";
    public static final String COLUMN_REVOKED_AT = "revoked_at";
    public static final String COLUMN_STATUS = "status";
    /** What a row is for, holding an enum's name, e.g. a challenge's or a file's purpose. */
    public static final String COLUMN_PURPOSE = "purpose";
    /** Runs or sends claimed so far, on a table worked through by a retry job. */
    public static final String COLUMN_ATTEMPTS = "attempts";
    /** When a row is next due for its retry job; while a run holds it, the end of the run's lease. */
    public static final String COLUMN_NEXT_ATTEMPT_AT = "next_attempt_at";

    /* ---------- Conditional updates ---------- */
    /** What a conditional update returns when its condition no longer held, e.g. another caller changed the row. */
    public static final int NO_ROWS_CHANGED = 0;

    /* ---------- LIKE patterns ---------- */
    /** Escape character of {@code LIKE} patterns built by {@code LikePatterns}; a query names it {@code ESCAPE '!'}. */
    public static final String LIKE_ESCAPE = "!";
    /** {@code LIKE} wildcard for any run of characters. */
    public static final String LIKE_ANY_STRING = "%";
    /** {@code LIKE} wildcard for any one character. */
    public static final String LIKE_ANY_CHAR = "_";

    /* ---------- Messages (String.format) ---------- */
    public static final String MSG_MISSING_MODULE_DB = "No database settings for module %s: add %s.modules.%s";
    public static final String MSG_NO_MODULE_TRANSACTION =
            "No %s transaction is active: write events, processed markers and idempotency records inside the module's "
                    + "transaction";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_ID = "id";
    public static final String FIELD_NOW = "now";
    public static final String FIELD_PAGE_REQUEST = "pageRequest";
    public static final String FIELD_ID_OF = "idOf";
    public static final String FIELD_VERSION = "version";
    public static final String FIELD_UPDATED_BY = "updatedBy";
    public static final String FIELD_RANGE = "range";
    public static final String FIELD_ATTRIBUTE = "attribute";
    public static final String FIELD_ERROR = "error";
    public static final String FIELD_TEXT = "text";

    /**
     * Not instantiable.
     */
    private PersistenceConstants() {
    }
}
