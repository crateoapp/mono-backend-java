package com.crateo.customer.core.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Query parameters of {@code DELETE /business/logo}: the settings version the caller last read, so a removal on top of
 * a newer one is refused.
 */
public class BusinessVersionReq {

    @NotNull
    @PositiveOrZero
    private Long version;

    /**
     * Returns the settings version the caller last read.
     *
     * @return the {@code version}
     */
    public Long getVersion() {
        return version;
    }

    /**
     * Sets the settings version the caller last read.
     *
     * @param version the version
     */
    public void setVersion(Long version) {
        this.version = version;
    }
}
