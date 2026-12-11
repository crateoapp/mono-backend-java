package com.crateo.inventory.api;

/**
 * Constants of InventoryModule's public contract.
 */
public final class InventoryApiConstants {

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_IDEMPOTENCY_KEY = "idempotencyKey";
    public static final String FIELD_CREATED_BY = "createdBy";
    public static final String FIELD_LOCATION_ID = "locationId";

    /**
     * Not instantiable.
     */
    private InventoryApiConstants() {
    }
}
