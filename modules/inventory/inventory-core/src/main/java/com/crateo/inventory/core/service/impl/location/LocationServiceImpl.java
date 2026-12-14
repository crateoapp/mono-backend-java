package com.crateo.inventory.core.service.impl.location;

import static com.crateo.inventory.core.constant.InventoryConstants.INVENTORY_COMMAND_IDEMPOTENCY;
import static com.crateo.inventory.core.constant.location.LocationConstants.DEFAULT_LOCATION_NAME;
import static com.crateo.inventory.core.constant.location.LocationConstants.DETAIL_LOCATION_CHANGED;
import static com.crateo.inventory.core.constant.location.LocationConstants.DETAIL_LOCATION_NAME_TAKEN;
import static com.crateo.inventory.core.constant.location.LocationConstants.DETAIL_LOCATION_NOT_FOUND;
import static com.crateo.inventory.core.constant.location.LocationConstants.OPERATION_CREATE_DEFAULT_LOCATION;

import com.crateo.inventory.api.dto.command.CreateDefaultLocationCommand;
import com.crateo.inventory.api.dto.query.ActiveLocationsQuery;
import com.crateo.inventory.api.dto.result.CreateDefaultLocationResult;
import com.crateo.inventory.api.dto.result.FindActiveLocationsResult;
import com.crateo.inventory.core.config.InventoryTransactional;
import com.crateo.inventory.core.entity.Location;
import com.crateo.inventory.core.enums.LocationType;
import com.crateo.inventory.core.model.location.LocationEdit;
import com.crateo.inventory.core.model.location.LocationListQuery;
import com.crateo.inventory.core.model.location.LocationStatusChange;
import com.crateo.inventory.core.model.location.NewLocation;
import com.crateo.inventory.core.model.location.StoredLocation;
import com.crateo.inventory.core.repo.LocationRepo;
import com.crateo.inventory.core.service.location.LocationService;
import com.crateo.platform.contracts.Enums;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.IdRange;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * The {@code LocationService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class LocationServiceImpl implements LocationService {

    private static final Logger log = LoggerFactory.getLogger(LocationServiceImpl.class);

    private final Clock clock;
    private final LocationRepo locationRepo;
    private final CommandIdempotency commandIdempotency;

    /**
     * Creates the service.
     *
     * @param clock              the clock that stamps each location
     * @param locationRepo       the location rows
     * @param commandIdempotency the inventory module's command idempotency
     */
    public LocationServiceImpl(
            Clock clock,
            LocationRepo locationRepo,
            @Qualifier(INVENTORY_COMMAND_IDEMPOTENCY) CommandIdempotency commandIdempotency
    ) {
        this.clock = clock;
        this.locationRepo = locationRepo;
        this.commandIdempotency = commandIdempotency;
    }

    @Override
    @InventoryTransactional
    public CreateDefaultLocationResult createDefault(CreateDefaultLocationCommand command) {
        return commandIdempotency.call(OPERATION_CREATE_DEFAULT_LOCATION, command.idempotencyKey(), command,
                CreateDefaultLocationResult.class, () -> {
                    UUID locationId = Ids.newId();
                    locationRepo.save(new Location(locationId, clock.instant(), command.createdBy(),
                            command.businessId(), LocationType.WAREHOUSE, DEFAULT_LOCATION_NAME));
                    log.info("Created default location {} ({}) for business {} by user {}", locationId,
                            DEFAULT_LOCATION_NAME, command.businessId(), command.createdBy());
                    return new CreateDefaultLocationResult(locationId);
                });
    }

    @Override
    @InventoryTransactional(readOnly = true)
    public FindActiveLocationsResult findActive(ActiveLocationsQuery query) {
        return new FindActiveLocationsResult(locationRepo.findActiveIds(query.locationIds()));
    }

    @Override
    @InventoryTransactional
    public StoredLocation create(NewLocation newLocation) {
        UUID locationId = Ids.newId();
        String name = StringUtils.normalizeSpace(newLocation.name());
        Location location = new Location(locationId, clock.instant(), newLocation.createdBy(),
                newLocation.businessId(), newLocation.type(), name);
        try {
            locationRepo.saveAndFlush(location);
        } catch (DataIntegrityViolationException e) {
            throw nameTaken(name, e);
        }
        log.info("Created location {} ({}) for business {} by user {}", locationId, name, newLocation.businessId(),
                newLocation.createdBy());
        return StoredLocation.from(location);
    }

    @Override
    @InventoryTransactional(readOnly = true)
    public CursorPage<StoredLocation> list(LocationListQuery query) {
        CursorPageRequest pageRequest = query.pageRequest();
        IdRange range = IdCursors.bounds(pageRequest);
        List<Location> fetched = locationRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()),
                range.lower(), range.upper(), query.active(), Enums.nameOrNull(query.type()));
        CursorPage<Location> rows = IdCursors.page(fetched, pageRequest, Location::getId);
        return CursorPage.of(rows.items().stream().map(StoredLocation::from).toList(), rows.nextCursor());
    }

    @Override
    @InventoryTransactional
    public StoredLocation update(LocationEdit edit) {
        Location location = currentAt(edit.locationId(), edit.version());
        String name = StringUtils.normalizeSpace(edit.name());
        location.changeDetails(name, edit.type(), edit.updatedBy(), clock.instant());
        try {
            locationRepo.flush();
        } catch (DataIntegrityViolationException e) {
            throw nameTaken(name, e);
        } catch (OptimisticLockingFailureException e) {
            throw changed(edit.locationId(), edit.version(), e);
        }
        log.info("Saved location {} ({}) as {} version {} by user {}", edit.locationId(), name, edit.type(),
                location.getVersion(), edit.updatedBy());
        return StoredLocation.from(location);
    }

    @Override
    @InventoryTransactional
    public StoredLocation changeStatus(LocationStatusChange change) {
        UUID locationId = change.locationId();
        Location location = currentAt(locationId, change.version());
        if (location.isActive() == change.active()) {
            return StoredLocation.from(location);
        }
        location.changeActive(change.active(), change.updatedBy(), clock.instant());
        try {
            locationRepo.flush();
        } catch (OptimisticLockingFailureException e) {
            throw changed(locationId, change.version(), e);
        }
        log.info("Set location {} ({}) active={} as version {} by user {}", locationId, location.getName(),
                change.active(), location.getVersion(), change.updatedBy());
        return StoredLocation.from(location);
    }

    /**
     * Reads location {@code locationId} of the current tenant, refusing it unless still at {@code version}.
     *
     * @param locationId the location
     * @param version    the version the caller read
     * @return the location
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when the tenant has no such location; with
     *                         {@code COMMON_CONFLICT} when its version differs
     */
    private Location currentAt(UUID locationId, long version) {
        Location location = locationRepo.findById(locationId).orElseThrow(() -> notFound(locationId));
        if (location.getVersion() != version) {
            throw changed(locationId, version, null);
        }
        return location;
    }

    /**
     * Returns the error for a location the current tenant does not have.
     *
     * @param locationId the location asked for
     * @return the {@code COMMON_NOT_FOUND} error
     */
    private static CrateoException notFound(UUID locationId) {
        return new CrateoException(CommonErrorCode.NOT_FOUND, String.format(DETAIL_LOCATION_NOT_FOUND, locationId));
    }

    /**
     * Returns the error for a change made on top of an older version.
     *
     * @param locationId the location
     * @param version    the version the caller read
     * @param cause      the optimistic-lock failure, if one showed it
     * @return the {@code COMMON_CONFLICT} error
     */
    private static CrateoException changed(UUID locationId, long version, @Nullable Throwable cause) {
        return new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_LOCATION_CHANGED, locationId,
                version), cause);
    }

    /**
     * Returns the error for a name another of the business's locations has, which the unique index refused.
     *
     * @param name  the name
     * @param cause the constraint violation
     * @return the {@code COMMON_CONFLICT} error
     */
    private static CrateoException nameTaken(String name, Throwable cause) {
        return new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_LOCATION_NAME_TAKEN, name), cause);
    }
}
