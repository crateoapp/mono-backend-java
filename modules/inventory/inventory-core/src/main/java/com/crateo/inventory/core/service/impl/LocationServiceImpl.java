package com.crateo.inventory.core.service.impl;

import static com.crateo.inventory.core.constant.InventoryConstants.INVENTORY_COMMAND_IDEMPOTENCY;
import static com.crateo.inventory.core.constant.LocationConstants.DEFAULT_LOCATION_NAME;
import static com.crateo.inventory.core.constant.LocationConstants.OPERATION_CREATE_DEFAULT_LOCATION;

import com.crateo.inventory.api.dto.command.CreateDefaultLocationCommand;
import com.crateo.inventory.api.dto.query.ActiveLocationsQuery;
import com.crateo.inventory.api.dto.result.CreateDefaultLocationResult;
import com.crateo.inventory.api.dto.result.FindActiveLocationsResult;
import com.crateo.inventory.core.config.InventoryTransactional;
import com.crateo.inventory.core.entity.Location;
import com.crateo.inventory.core.enums.LocationType;
import com.crateo.inventory.core.repo.LocationRepo;
import com.crateo.inventory.core.service.LocationService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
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
}
