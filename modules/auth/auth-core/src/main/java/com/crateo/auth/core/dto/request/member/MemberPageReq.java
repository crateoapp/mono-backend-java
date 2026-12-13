package com.crateo.auth.core.dto.request.member;

import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.platform.core.web.CursorPageReq;
import org.jspecify.annotations.Nullable;

/**
 * Query parameters of {@code GET /members}: the page, and optionally the only status to list.
 */
public class MemberPageReq extends CursorPageReq {

    private @Nullable MembershipStatus status;

    /**
     * Returns the only status to list.
     *
     * @return the {@code status}, or {@code null} for every member
     */
    public @Nullable MembershipStatus getStatus() {
        return status;
    }

    /**
     * Sets the only status to list.
     *
     * @param status the status, or {@code null} for every member
     */
    public void setStatus(@Nullable MembershipStatus status) {
        this.status = status;
    }
}
