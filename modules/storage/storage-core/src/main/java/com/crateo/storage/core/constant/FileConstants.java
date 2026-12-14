package com.crateo.storage.core.constant;

/**
 * Constants for stored files: the {@code stored_file} table, object keys, image types, each purpose's limits, the
 * idempotent operation and the messages. Columns shared with other modules' tables are in
 * {@code PersistenceConstants}.
 */
public final class FileConstants {

    /* ---------- Table and columns ---------- */
    public static final String TABLE_STORED_FILE = "stored_file";
    public static final String COLUMN_CONTENT_TYPE = "content_type";
    public static final String COLUMN_SIZE_BYTES = "size_bytes";
    public static final String COLUMN_SHA256 = "sha256";
    public static final String COLUMN_DELETED_AT = "deleted_at";
    public static final int MAX_CONTENT_TYPE_LENGTH = 100;

    /* ---------- Object keys ---------- */
    /** An object's key in the bucket: {@code <visibility prefix>/<businessId>/<fileId>}. */
    public static final String OBJECT_KEY_FORMAT = "%s/%s/%s";
    /** Prefix of public objects; the bucket policy allows anonymous reads of it, and of nothing else. */
    public static final String KEY_PREFIX_PUBLIC = "public";
    public static final String KEY_PREFIX_PRIVATE = "private";
    /**
     * {@code Cache-Control} of public objects: a file never changes under its key (a new logo gets a new
     * {@code fileId}), so browsers keep it for a year.
     */
    public static final String PUBLIC_CACHE_CONTROL = "public, max-age=31536000, immutable";

    /* ---------- Image types ---------- */
    public static final String CONTENT_TYPE_PNG = "image/png";
    public static final String CONTENT_TYPE_JPEG = "image/jpeg";
    /** The eight bytes every PNG starts with, in lower-case hex. */
    public static final String PNG_SIGNATURE_HEX = "89504e470d0a1a0a";
    /** The three bytes every JPEG starts with (start-of-image, then a marker), in lower-case hex. */
    public static final String JPEG_SIGNATURE_HEX = "ffd8ff";
    /** ImageIO's reader format names. */
    public static final String IMAGEIO_FORMAT_PNG = "png";
    public static final String IMAGEIO_FORMAT_JPEG = "jpeg";
    /** The only image read from a file: logos hold one. */
    public static final int FIRST_IMAGE = 0;

    /* ---------- Business logo ---------- */
    public static final int LOGO_MAX_BYTES = 1024 * 1024;
    public static final int LOGO_MIN_SIDE_PIXELS = 64;
    public static final int LOGO_MAX_SIDE_PIXELS = 2048;

    /* ---------- Idempotent operations ---------- */
    /** {@code CommandIdempotency} operation of {@code StoredFileService.store}. */
    public static final String OPERATION_STORE_FILE = "storage.store-file";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_SHA256 = "sha256";
    public static final String FIELD_COMMAND = "command";
    public static final String FIELD_FINGERPRINT = "fingerprint";
    public static final String FIELD_VISIBILITY = "visibility";
    public static final String FIELD_FILE_RECORD = "fileRecord";

    /* ---------- Messages ---------- */
    public static final String DETAIL_FILE_TOO_LARGE = "A %s file must be at most %d bytes, but this one is %d";
    public static final String DETAIL_TYPE_NOT_ALLOWED = "A %s file must be one of %s";
    public static final String DETAIL_IMAGE_UNREADABLE = "The %s image could not be read";
    public static final String DETAIL_IMAGE_SIZE =
            "A %s image must be %d to %d pixels on each side, but this one is %d x %d";
    public static final String MSG_NO_IMAGE_READER = "This JVM has no ImageIO reader for %s";
    public static final String MSG_FILE_CHECKS_MISMATCH = "Expected one FileCheck per FilePurpose %s, but got %s";

    /**
     * Not instantiable.
     */
    private FileConstants() {
    }
}
