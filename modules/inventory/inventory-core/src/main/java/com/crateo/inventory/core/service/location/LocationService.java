package com.crateo.inventory.core.service.location;

import com.crateo.inventory.api.dto.command.CreateDefaultLocationCommand;
import com.crateo.inventory.api.dto.query.ActiveLocationsQuery;
import com.crateo.inventory.api.dto.result.CreateDefaultLocationResult;
import com.crateo.inventory.api.dto.result.FindActiveLocationsResult;
import com.crateo.inventory.core.model.location.LocationEdit;
import com.crateo.inventory.core.model.location.LocationListQuery;
import com.crateo.inventory.core.model.location.LocationStatusChange;
import com.crateo.inventory.core.model.location.NewLocation;
import com.crateo.inventory.core.model.location.StoredLocation;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.page.CursorPage;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Creates, lists, changes and reads locations, a business's warehouses and branches.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface LocationService {

    /**
     * Creates the default location of business {@code command.businessId()} in one {@code @InventoryTransactional}
     * transaction, once per {@code command.idempotencyKey()}: the first call stores an active {@code WAREHOUSE}
     * named {@code DEFAULT_LOCATION_NAME} with a new UUIDv7 and {@code createdBy}; a repeat with the same command
     * returns the first location's ID and writes nothing. The caller must already run in
     * {@code TenantContext.callAs(command.businessId())}, entered before the transaction starts, since the location
     * and the idempotency record belong to that tenant.
     *
     * @param command what to create
     * @return the created location
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws CrateoException              with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was already used for
     *                                      a different command
     * @throws IllegalStateException        when no tenant scope is active
     */
    CreateDefaultLocationResult createDefault(@NotNull @Valid CreateDefaultLocationCommand command);

    /**
     * Returns which of {@code query.locationIds()} are active locations of the current tenant, in a read-only
     * {@code @InventoryTransactional} transaction. The caller must already run in
     * {@code TenantContext.callAs(query.businessId())}.
     *
     * @param query the business and the IDs to check
     * @return the matching IDs, possibly none
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws IllegalStateException        when no tenant scope is active
     */
    FindActiveLocationsResult findActive(@NotNull @Valid ActiveLocationsQuery query);

    /**
     * Adds an active location with a new UUIDv7 and the name trimmed, each run of whitespace in it made one space, in
     * one {@code @InventoryTransactional} transaction. The caller must already run in
     * {@code newLocation.businessId()}'s {@code TenantContext}.
     *
     * @param newLocation the business, the user, the name and the type
     * @return the location at its first version
     * @throws ConstraintViolationException when {@code newLocation} is null or invalid
     * @throws CrateoException              with {@code COMMON_CONFLICT} when the business already has a location of
     *                                      that name, ignoring case and accents
     */
    StoredLocation create(@NotNull @Valid NewLocation newLocation);

    /**
     * Returns one page of the current tenant's locations, by creation in the page request's direction, in a read-only
     * {@code @InventoryTransactional} transaction.
     *
     * @param query the filters and the page asked for
     * @return the page
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when the cursor is not one this list
     *                                      returned, or was read in the other direction
     */
    CursorPage<StoredLocation> list(@NotNull @Valid LocationListQuery query);

    /**
     * Renames location {@code edit.locationId()} to the name normalized as {@code create} does and sets its type, in
     * one {@code @InventoryTransactional} transaction, only if it is still at {@code edit.version()}.
     *
     * @param edit the location, the version read, the user, the name and the type
     * @return the location at its new version
     * @throws ConstraintViolationException when {@code edit} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current tenant has no such
     *                                      location; with {@code COMMON_CONFLICT} when it changed since
     *                                      {@code edit.version()}, or another location has the name
     */
    StoredLocation update(@NotNull @Valid LocationEdit edit);

    /**
     * Deactivates or reactivates location {@code change.locationId()} in one {@code @InventoryTransactional}
     * transaction, only if it is still at {@code change.version()}. A location already in the asked state is returned
     * as it is. Stock on hand is not checked yet: the stock ledger adds that refusal.
     *
     * @param change the location, the version read, the user and the new state
     * @return the location, at its new version if it changed
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current tenant has no such
     *                                      location; with {@code COMMON_CONFLICT} when it changed since
     *                                      {@code change.version()}
     */
    StoredLocation changeStatus(@NotNull @Valid LocationStatusChange change);
}
