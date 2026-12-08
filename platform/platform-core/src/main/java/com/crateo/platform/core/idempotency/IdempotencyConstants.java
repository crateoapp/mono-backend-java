package com.crateo.platform.core.idempotency;

/**
 * Constants for command idempotency: the {@code idempotency_record} statements and columns, the request hash
 * algorithm, and the idempotency messages and field names.
 */
public final class IdempotencyConstants {

    /** Column size of {@code idempotency_record.operation} (see the platform changelog). */
    public static final int MAX_OPERATION_LENGTH = 64;
    public static final String SHA_256 = "SHA-256";
    public static final String INSERT_IDEMPOTENCY_RECORD_SQL = "INSERT INTO idempotency_record (business_id, "
            + "operation, idempotency_key, request_hash, created_at) VALUES (?, ?, ?, ?, ?)";
    public static final String UPDATE_IDEMPOTENCY_RESPONSE_SQL = "UPDATE idempotency_record SET response = ? "
            + "WHERE business_id = ? AND operation = ? AND idempotency_key = ?";
    public static final String SELECT_IDEMPOTENCY_RECORD_SQL = "SELECT request_hash, response "
            + "FROM idempotency_record WHERE business_id = ? AND operation = ? AND idempotency_key = ?";
    public static final String COLUMN_REQUEST_HASH = "request_hash";
    public static final String COLUMN_RESPONSE = "response";
    public static final String MSG_IDEMPOTENCY_KEY_REUSED =
            "Idempotency key %s was already used for %s with a different request";
    public static final String MSG_IDEMPOTENCY_RESPONSE_MISSING = "Idempotency record for %s %s has no response";
    public static final String MSG_NO_DIGEST = "Message digest %s is not available";
    /** {@code StoredRecord.toString} format: the hash as hex, then the response. */
    public static final String STORED_RECORD_FORMAT = "StoredRecord[requestHash=%s, response=%s]";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_OPERATION = "operation";
    public static final String FIELD_REQUEST = "request";
    public static final String FIELD_RESULT_TYPE = "resultType";
    public static final String FIELD_REQUEST_HASHER = "requestHasher";
    public static final String FIELD_ALGORITHM = "algorithm";

    /**
     * Not instantiable.
     */
    private IdempotencyConstants() {
    }
}
