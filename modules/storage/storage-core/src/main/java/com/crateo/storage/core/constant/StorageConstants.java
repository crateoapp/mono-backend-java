package com.crateo.storage.core.constant;

/**
 * Constants shared across the storage module: its persistence wiring (names prefixed {@code STORAGE_}), its settings
 * and its adapter selection. File constants are in {@code FileConstants}.
 */
public final class StorageConstants {

    /* ---------- Persistence wiring ---------- */
    public static final String STORAGE_MODULE = "storage";
    public static final String STORAGE_CORE_PACKAGE = "com.crateo.storage.core";
    public static final String STORAGE_DATA_SOURCE = "storageDataSource";
    public static final String STORAGE_LIQUIBASE = "storageLiquibase";
    public static final String STORAGE_ENTITY_MANAGER_FACTORY = "storageEntityManagerFactory";
    public static final String STORAGE_TRANSACTION_MANAGER = "storageTransactionManager";
    public static final String STORAGE_COMMAND_IDEMPOTENCY = "storageCommandIdempotency";

    /* ---------- Settings ---------- */
    public static final String STORAGE_PROPERTIES_PREFIX = "crateo.storage";
    /** Default lifetime of a signed download link. */
    public static final String DEFAULT_PRESIGN_TTL = "15m";
    public static final int MIN_PRESIGN_TTL_MINUTES = 1;
    /** The longest S3 accepts for a link signed with SigV4. */
    public static final int MAX_PRESIGN_TTL_DAYS = 7;
    /**
     * Credentials sent to a local S3 emulator, which ignores them; used only when {@code crateo.storage.s3.endpoint}
     * is set, never against AWS.
     */
    public static final String EMULATOR_ACCESS_KEY_ID = "crateo-emulator";
    public static final String EMULATOR_SECRET_ACCESS_KEY = "crateo-emulator";
    /** Base URL of public objects in AWS: the bucket's virtual-hosted endpoint, {@code bucket} then {@code region}. */
    public static final String AWS_PUBLIC_BASE_URL_FORMAT = "https://%s.s3.%s.amazonaws.com";
    /** Base URL of public objects on an emulator, which uses path-style addressing: endpoint, then bucket. */
    public static final String EMULATOR_PUBLIC_BASE_URL_FORMAT = "%s/%s";
    /** A public object's URL: the base URL, then the object key. */
    public static final String PUBLIC_URL_FORMAT = "%s/%s";
    public static final String URL_PATH_SEPARATOR = "/";

    /* ---------- Adapter selection ---------- */
    /** Selects the storage module's port adapter; {@code local} (the default) runs it in this process. */
    public static final String STORAGE_MODE_PROPERTY = "crateo.modules.storage.mode";

    /**
     * Not instantiable.
     */
    private StorageConstants() {
    }
}
