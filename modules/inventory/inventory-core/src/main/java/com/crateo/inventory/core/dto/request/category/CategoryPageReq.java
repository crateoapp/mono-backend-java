package com.crateo.inventory.core.dto.request.category;

import com.crateo.platform.core.web.CursorPageReq;
import org.jspecify.annotations.Nullable;

/**
 * Query parameters of {@code GET /categories}: the page, and optionally whether to list only active or inactive
 * categories.
 */
public class CategoryPageReq extends CursorPageReq {

    private @Nullable Boolean active;

    /**
     * Returns whether to list only active or only inactive categories.
     *
     * @return the {@code active}, or {@code null} for both
     */
    public @Nullable Boolean getActive() {
        return active;
    }

    /**
     * Sets whether to list only active or only inactive categories.
     *
     * @param active the state, or {@code null} for both
     */
    public void setActive(@Nullable Boolean active) {
        this.active = active;
    }
}
