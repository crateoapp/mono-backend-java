package com.crateo.inventory.core.constant;

/**
 * Constants for locations (warehouses and branches): the default location every business starts with, the
 * {@code location} table and its columns, field names, and the idempotent operation that creates the default.
 */
public final class LocationConstants {

    /** The location sign-up creates (PRD M1). */
    public static final String DEFAULT_LOCATION_NAME = "Main warehouse";
    /** Longest location name allowed, the size of {@code location.name}. */
    public static final int MAX_LOCATION_NAME_LENGTH = 100;

    /* ---------- Table and columns ---------- */
    public static final String TABLE_LOCATION = "location";
    public static final String COLUMN_NAME = "name";
    public static final String COLUMN_TYPE = "type";
    public static final String COLUMN_ACTIVE = "active";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_NAME = "name";
    public static final String FIELD_TYPE = "type";

    /* ---------- Idempotent operations ---------- */
    /** {@code CommandIdempotency} operation of {@code LocationService.createDefault}. */
    public static final String OPERATION_CREATE_DEFAULT_LOCATION = "inventory.create-default-location";

    /**
     * Not instantiable.
     */
    private LocationConstants() {
    }
}
