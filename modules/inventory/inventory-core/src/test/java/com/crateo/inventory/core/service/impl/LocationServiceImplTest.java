package com.crateo.inventory.core.service.impl;

import static com.crateo.inventory.core.InventoryTestFixtures.CLOCK;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.createDefaultLocationCommand;
import static com.crateo.inventory.core.constant.LocationConstants.DEFAULT_LOCATION_NAME;
import static com.crateo.inventory.core.constant.LocationConstants.OPERATION_CREATE_DEFAULT_LOCATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.inventory.api.dto.command.CreateDefaultLocationCommand;
import com.crateo.inventory.api.dto.query.ActiveLocationsQuery;
import com.crateo.inventory.api.dto.result.CreateDefaultLocationResult;
import com.crateo.inventory.api.dto.result.FindActiveLocationsResult;
import com.crateo.inventory.core.entity.Location;
import com.crateo.inventory.core.enums.LocationType;
import com.crateo.inventory.core.repo.LocationRepo;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.stubbing.OngoingStubbing;

/**
 * Unit tests for {@code LocationServiceImpl}: the first call stores the default location through
 * {@code CommandIdempotency}; a repeat returns the stored result without touching the repository; {@code findActive}
 * wraps the repository's active IDs.
 */
class LocationServiceImplTest {

    private static final int WORK_ARGUMENT = 4;

    private final LocationRepo locationRepo = mock(LocationRepo.class);
    private final CommandIdempotency commandIdempotency = mock(CommandIdempotency.class);
    private final LocationServiceImpl locationServiceImpl =
            new LocationServiceImpl(CLOCK, locationRepo, commandIdempotency);

    /**
     * Verifies the first call runs the work under {@code OPERATION_CREATE_DEFAULT_LOCATION} and the command's key,
     * saves an active {@code WAREHOUSE} named {@code DEFAULT_LOCATION_NAME} for the business, and returns the new ID.
     */
    @Test
    void firstCallSavesTheDefaultLocation() {
        CreateDefaultLocationCommand command = createDefaultLocationCommand();
        stubIdempotency(command).thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(WORK_ARGUMENT).get());

        CreateDefaultLocationResult result = locationServiceImpl.createDefault(command);

        ArgumentCaptor<Location> saved = ArgumentCaptor.forClass(Location.class);
        verify(locationRepo).save(saved.capture());
        Location location = saved.getValue();
        assertThat(result).isEqualTo(new CreateDefaultLocationResult(location.getId()));
        assertThat(location.getBusinessId()).isEqualTo(command.businessId());
        assertThat(location.getName()).isEqualTo(DEFAULT_LOCATION_NAME);
        assertThat(location.getType()).isEqualTo(LocationType.WAREHOUSE);
        assertThat(location.isActive()).isTrue();
        assertThat(location.getCreatedBy()).isEqualTo(command.createdBy());
        assertThat(location.getCreatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies a repeat returns the result {@code CommandIdempotency} stored and never saves a second location.
     */
    @Test
    void repeatReturnsStoredResultWithoutSaving() {
        CreateDefaultLocationCommand command = createDefaultLocationCommand();
        CreateDefaultLocationResult stored = new CreateDefaultLocationResult(Ids.newId());
        stubIdempotency(command).thenReturn(stored);

        CreateDefaultLocationResult result = locationServiceImpl.createDefault(command);

        assertThat(result).isSameAs(stored);
        verifyNoInteractions(locationRepo);
    }

    /**
     * Verifies {@code findActive} passes the query's IDs to {@code findActiveIds} and wraps what it returns.
     */
    @Test
    void findActiveReturnsTheActiveIds() {
        UUID activeId = Ids.newId();
        ActiveLocationsQuery query = new ActiveLocationsQuery(Ids.newId(), Set.of(activeId, Ids.newId()));
        when(locationRepo.findActiveIds(query.locationIds())).thenReturn(Set.of(activeId));

        FindActiveLocationsResult result = locationServiceImpl.findActive(query);

        assertThat(result.locationIds()).containsExactly(activeId);
    }

    /**
     * Starts stubbing {@code CommandIdempotency.call} for exactly this command's operation, key, request and result
     * type, so a call with anything else returns {@code null} and fails the test.
     *
     * @param command the command
     * @return the stubbing to complete
     */
    private OngoingStubbing<CreateDefaultLocationResult> stubIdempotency(CreateDefaultLocationCommand command) {
        return when(commandIdempotency.call(eq(OPERATION_CREATE_DEFAULT_LOCATION), eq(command.idempotencyKey()),
                eq(command), eq(CreateDefaultLocationResult.class), any()));
    }
}
