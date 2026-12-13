package com.crateo.auth.core.dto.request.invite;

import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.platform.core.web.CursorPageReq;
import org.jspecify.annotations.Nullable;

/**
 * Query parameters of {@code GET /invites}: the page, and optionally the only status to list.
 */
public class InvitePageReq extends CursorPageReq {

    private @Nullable InvitationStatus status;

    /**
     * Returns the only status to list.
     *
     * @return the {@code status}, or {@code null} for every invite
     */
    public @Nullable InvitationStatus getStatus() {
        return status;
    }

    /**
     * Sets the only status to list.
     *
     * @param status the status, or {@code null} for every invite
     */
    public void setStatus(@Nullable InvitationStatus status) {
        this.status = status;
    }
}
