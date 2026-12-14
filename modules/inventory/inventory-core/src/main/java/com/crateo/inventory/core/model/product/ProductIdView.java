package com.crateo.inventory.core.model.product;

import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * Projection of a product to its ID alone, so a list page's query selects only the {@code id} column.
 */
public interface ProductIdView {

    /**
     * Returns the product's ID.
     *
     * @return the ID
     */
    @NonNull UUID getId();
}
