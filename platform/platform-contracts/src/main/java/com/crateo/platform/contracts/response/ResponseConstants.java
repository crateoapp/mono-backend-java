package com.crateo.platform.contracts.response;

/**
 * Constants for the success response bodies: the field names used in validation messages and the paging message.
 */
public final class ResponseConstants {

    /* ---------- Field names used in validation messages ---------- */

    public static final String FIELD_DATA = "data";
    public static final String FIELD_PAGE = "page";
    public static final String FIELD_MAPPER = "mapper";

    /* ---------- Message templates ---------- */

    public static final String MSG_PAGE_MISMATCH = "page.hasMore must be true exactly when page.nextCursor is not blank";

    /**
     * Prevents instantiation of this constants' holder.
     */
    private ResponseConstants() {
    }
}
