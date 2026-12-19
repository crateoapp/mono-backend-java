package com.crateo.inventory.api;

import com.crateo.inventory.api.dto.query.ActiveLocationsQuery;
import com.crateo.inventory.api.dto.query.ProductsQuery;
import com.crateo.inventory.api.dto.result.FindActiveLocationsResult;
import com.crateo.inventory.api.dto.result.FindProductsResult;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.NonNull;

/**
 * InventoryModule's query port for other modules; reads only. Treat every call as remote, like
 * {@code InventoryCommandApi}. The caller holds no {@code TenantContext} scope when it calls, or the scope of the
 * business it names: the adapter sets the scope each query needs.
 */
public interface InventoryQueryApi {

    /**
     * Returns which of {@code query.locationIds()} are active locations of {@code query.businessId()}. Changes
     * nothing.
     *
     * @param query the business and the IDs to check
     * @return the matching IDs, possibly none
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for another business, or
     *                               the system scope
     */
    @NonNull
    FindActiveLocationsResult findActiveLocations(@NotNull @Valid ActiveLocationsQuery query);

    /**
     * Returns which of {@code query.productIds()} are products of business {@code query.businessId()}, active or not,
     * each with its units. Changes nothing.
     *
     * @param query the business and the IDs to look up
     * @return the matching products, possibly none
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for another business, or
     *                               the system scope
     */
    @NonNull
    FindProductsResult findProducts(@NotNull @Valid ProductsQuery query);
}
