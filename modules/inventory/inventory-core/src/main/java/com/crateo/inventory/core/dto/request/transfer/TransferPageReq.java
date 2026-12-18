package com.crateo.inventory.core.dto.request.transfer;

import com.crateo.inventory.core.enums.TransferStatus;
import com.crateo.platform.core.web.CursorPageReq;
import org.jspecify.annotations.Nullable;

/**
 * Query parameters of {@code GET /stock/locations/{locationId}/transfers}: the page, and optionally the only status
 * to list.
 */
public class TransferPageReq extends CursorPageReq {

    private @Nullable TransferStatus status;

    /**
     * Returns the only status to list.
     *
     * @return the {@code status}, or {@code null} for all
     */
    public @Nullable TransferStatus getStatus() {
        return status;
    }

    /**
     * Sets the only status to list.
     *
     * @param status the status, or {@code null} for all
     */
    public void setStatus(@Nullable TransferStatus status) {
        this.status = status;
    }
}
