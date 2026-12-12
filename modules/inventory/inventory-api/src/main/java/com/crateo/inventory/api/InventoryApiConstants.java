package com.crateo.inventory.api;

/**
 * Constants of InventoryModule's public contract.
 */
public final class InventoryApiConstants {

    /** Fewest location IDs one {@code ActiveLocationsQuery} may ask about. */
    public static final int MIN_LOCATION_IDS = 1;

    /** Most location IDs one {@code ActiveLocationsQuery} may ask about. */
    public static final int MAX_LOCATION_IDS = 100;

    /**
     * Not instantiable.
     */
    private InventoryApiConstants() {
    }
}
