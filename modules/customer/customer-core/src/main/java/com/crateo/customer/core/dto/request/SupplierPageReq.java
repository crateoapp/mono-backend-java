package com.crateo.customer.core.dto.request;

import static com.crateo.customer.core.constant.SupplierConstants.MAX_SUPPLIER_NAME_LENGTH;

import com.crateo.platform.core.web.CursorPageReq;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Query parameters of {@code GET /suppliers}: the page, and optionally whether to list only active or inactive
 * suppliers and the text a name must start with.
 */
public class SupplierPageReq extends CursorPageReq {

    private @Nullable Boolean active;

    @Size(max = MAX_SUPPLIER_NAME_LENGTH)
    private @Nullable String namePrefix;

    /**
     * Returns whether to list only active or only inactive suppliers.
     *
     * @return the {@code active}, or {@code null} for both
     */
    public @Nullable Boolean getActive() {
        return active;
    }

    /**
     * Sets whether to list only active or only inactive suppliers.
     *
     * @param active the state, or {@code null} for both
     */
    public void setActive(@Nullable Boolean active) {
        this.active = active;
    }

    /**
     * Returns the text a name must start with, ignoring case and accents.
     *
     * @return the {@code namePrefix}, or {@code null} for every name
     */
    public @Nullable String getNamePrefix() {
        return namePrefix;
    }

    /**
     * Sets the text a name must start with.
     *
     * @param namePrefix the text, or {@code null} for every name
     */
    public void setNamePrefix(@Nullable String namePrefix) {
        this.namePrefix = namePrefix;
    }
}
