package com.crateo.inventory.core.dto.request.location;

import com.crateo.inventory.core.enums.LocationType;
import com.crateo.platform.core.web.CursorPageReq;
import org.jspecify.annotations.Nullable;

/**
 * Query parameters of {@code GET /locations}: the page, and optionally whether to list only active or inactive
 * locations and the only type to list.
 */
public class LocationPageReq extends CursorPageReq {

    private @Nullable Boolean active;

    private @Nullable LocationType type;

    /**
     * Returns whether to list only active or only inactive locations.
     *
     * @return the {@code active}, or {@code null} for both
     */
    public @Nullable Boolean getActive() {
        return active;
    }

    /**
     * Sets whether to list only active or only inactive locations.
     *
     * @param active the state, or {@code null} for both
     */
    public void setActive(@Nullable Boolean active) {
        this.active = active;
    }

    /**
     * Returns the only type to list.
     *
     * @return the {@code type}, or {@code null} for both
     */
    public @Nullable LocationType getType() {
        return type;
    }

    /**
     * Sets the only type to list.
     *
     * @param type the type, or {@code null} for both
     */
    public void setType(@Nullable LocationType type) {
        this.type = type;
    }
}
