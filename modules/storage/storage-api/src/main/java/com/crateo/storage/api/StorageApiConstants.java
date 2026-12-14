package com.crateo.storage.api;

/**
 * Constants of StorageModule's public contract: its error module, the size cap on any file, and field names.
 */
public final class StorageApiConstants {

    /** Module prefix of StorageModule's error codes, e.g. {@code STORAGE_FILE_TOO_LARGE}. */
    public static final String STORAGE_ERROR_MODULE = "STORAGE";

    /* ---------- Limits ---------- */
    /** Largest file any purpose accepts (10 MiB); each purpose has its own, smaller or equal, limit. */
    public static final int MAX_FILE_BYTES = 10 * 1024 * 1024;
    /** Smallest file accepted: one byte. */
    public static final int MIN_FILE_BYTES = 1;

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_FILE_ID = "fileId";
    public static final String FIELD_STORED_BY = "storedBy";
    public static final String FIELD_CONTENT = "content";
    public static final String FIELD_CONTENT_TYPE = "contentType";
    public static final String FIELD_SIZE_BYTES = "sizeBytes";
    public static final String FIELD_URL = "url";

    /* ---------- Masking ---------- */
    /** {@code StoreFileCommand.toString}: the content's size, never its bytes. */
    public static final String STORE_FILE_COMMAND_TO_STRING_FORMAT =
            "StoreFileCommand[idempotencyKey=%s, businessId=%s, purpose=%s, storedBy=%s, content=%d bytes]";
    /** {@code FileUrlResult.toString}: never the signed URL, which grants access to the file. */
    public static final String FILE_URL_RESULT_TO_STRING_FORMAT = "FileUrlResult[url=****, expiresAt=%s]";

    /**
     * Not instantiable.
     */
    private StorageApiConstants() {
    }
}
