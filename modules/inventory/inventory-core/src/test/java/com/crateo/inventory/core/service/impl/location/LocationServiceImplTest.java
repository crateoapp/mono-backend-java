package com.crateo.inventory.core.service.impl.location;

import static com.crateo.inventory.core.InventoryTestFixtures.BRANCH_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.CLOCK;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.branch;
import static com.crateo.inventory.core.InventoryTestFixtures.createDefaultLocationCommand;
import static com.crateo.inventory.core.constant.location.LocationConstants.DEFAULT_LOCATION_NAME;
import static com.crateo.inventory.core.constant.location.LocationConstants.DETAIL_LOCATION_CHANGED;
import static com.crateo.inventory.core.constant.location.LocationConstants.DETAIL_LOCATION_NAME_TAKEN;
import static com.crateo.inventory.core.constant.location.LocationConstants.DETAIL_LOCATION_NOT_FOUND;
import static com.crateo.inventory.core.constant.location.LocationConstants.OPERATION_CREATE_DEFAULT_LOCATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.inventory.api.dto.command.CreateDefaultLocationCommand;
import com.crateo.inventory.api.dto.query.ActiveLocationsQuery;
import com.crateo.inventory.api.dto.result.CreateDefaultLocationResult;
import com.crateo.inventory.api.dto.result.FindActiveLocationsResult;
import com.crateo.inventory.core.entity.Location;
import com.crateo.inventory.core.enums.LocationType;
import com.crateo.inventory.core.model.location.LocationEdit;
import com.crateo.inventory.core.model.location.LocationListQuery;
import com.crateo.inventory.core.model.location.LocationStatusChange;
import com.crateo.inventory.core.model.location.NewLocation;
import com.crateo.inventory.core.model.location.StoredLocation;
import com.crateo.inventory.core.repo.LocationRepo;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.IdRange;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.stubbing.OngoingStubbing;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Limit;

/**
 * Unit tests for {@code LocationServiceImpl}: the default location through {@code CommandIdempotency}, active IDs,
 * and creating, listing, editing and (de)activating locations, with their {@code NOT_FOUND} and {@code CONFLICT}
 * cases.
 */
class LocationServiceImplTest {

    private static final int WORK_ARGUMENT = 4;
    private static final int PAGE_SIZE = 1;
    private static final long STALE_VERSION = VERSION + 1;
    private static final String UNNORMALIZED_NAME = "  Ikeja \t  shop ";
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID USER_ID = Ids.newId();
    private static final UUID LOCATION_ID = Ids.newId();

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
     * Verifies {@code create} saves and flushes an active location with the name's spaces collapsed, for the business
     * and by the user, and returns it.
     */
    @Test
    void createSavesTheNormalizedName() {
        NewLocation newLocation = new NewLocation(BUSINESS_ID, USER_ID, UNNORMALIZED_NAME, LocationType.BRANCH);

        StoredLocation created = locationServiceImpl.create(newLocation);

        ArgumentCaptor<Location> saved = ArgumentCaptor.forClass(Location.class);
        verify(locationRepo).saveAndFlush(saved.capture());
        Location location = saved.getValue();
        assertThat(location.getName()).isEqualTo(BRANCH_NAME);
        assertThat(location.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(location.getCreatedBy()).isEqualTo(USER_ID);
        assertThat(location.getCreatedAt()).isEqualTo(NOW);
        assertThat(created).isEqualTo(StoredLocation.from(location));
        assertThat(created.active()).isTrue();
    }

    /**
     * Verifies {@code create} turns a unique-index clash into {@code CONFLICT} naming the normalized name, keeping the
     * cause.
     */
    @Test
    void createRefusesATakenName() {
        DataIntegrityViolationException clash = new DataIntegrityViolationException(BRANCH_NAME);
        when(locationRepo.saveAndFlush(any(Location.class))).thenThrow(clash);
        NewLocation newLocation = new NewLocation(BUSINESS_ID, USER_ID, UNNORMALIZED_NAME, LocationType.BRANCH);

        Throwable thrown = catchThrowable(() -> locationServiceImpl.create(newLocation));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_LOCATION_NAME_TAKEN, BRANCH_NAME));
        assertThat(thrown).hasCause(clash);
    }

    /**
     * Verifies {@code list} asks for one row more than the page, in the cursor's range with the filters, and returns
     * a full page with a next cursor.
     */
    @Test
    void listReturnsAPageWithFilters() {
        CursorPageRequest pageRequest = CursorPageRequest.first(PAGE_SIZE);
        IdRange range = IdCursors.bounds(pageRequest);
        List<Location> fetched = List.of(branch(BUSINESS_ID), branch(BUSINESS_ID));
        when(locationRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()), range.lower(),
                range.upper(), true, LocationType.BRANCH.name())).thenReturn(fetched);

        CursorPage<StoredLocation> page =
                locationServiceImpl.list(new LocationListQuery(true, LocationType.BRANCH, pageRequest));

        assertThat(page.items()).containsExactly(StoredLocation.from(fetched.getFirst()));
        assertThat(page.nextCursor()).isEqualTo(IdCursors.page(fetched, pageRequest, Location::getId).nextCursor());
    }

    /**
     * Verifies {@code list} without filters passes {@code null} for both and returns the last page empty.
     */
    @Test
    void listWithoutFilters() {
        CursorPageRequest pageRequest = CursorPageRequest.first();
        IdRange range = IdCursors.bounds(pageRequest);
        when(locationRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()), range.lower(),
                range.upper(), null, null)).thenReturn(List.of());

        CursorPage<StoredLocation> page = locationServiceImpl.list(new LocationListQuery(null, null, pageRequest));

        assertThat(page.items()).isEmpty();
        assertThat(page.nextCursor()).isNull();
    }

    /**
     * Verifies {@code update} changes the location at the asked version with the name normalized, flushes, and
     * returns it naming the user.
     */
    @Test
    void updateSavesTheChange() {
        Location location = stubLocation();

        StoredLocation saved = locationServiceImpl.update(edit(VERSION));

        verify(locationRepo).flush();
        assertThat(saved).isEqualTo(StoredLocation.from(location));
        assertThat(saved.name()).isEqualTo(BRANCH_NAME);
        assertThat(saved.type()).isEqualTo(LocationType.WAREHOUSE);
        assertThat(saved.updatedBy()).isEqualTo(USER_ID);
    }

    /**
     * Verifies {@code update} of a location missing from the business is {@code NOT_FOUND}.
     */
    @Test
    void updateOfMissingLocationIsNotFound() {
        when(locationRepo.findById(LOCATION_ID)).thenReturn(Optional.empty());

        Throwable thrown = catchThrowable(() -> locationServiceImpl.update(edit(VERSION)));

        assertFailure(thrown, CommonErrorCode.NOT_FOUND, String.format(DETAIL_LOCATION_NOT_FOUND, LOCATION_ID));
    }

    /**
     * Verifies {@code update} at a version other than the stored one is {@code CONFLICT} and flushes nothing.
     */
    @Test
    void updateAtStaleVersionConflicts() {
        Location location = stubLocation();

        Throwable thrown = catchThrowable(() -> locationServiceImpl.update(edit(STALE_VERSION)));

        assertFailure(thrown, CommonErrorCode.CONFLICT,
                String.format(DETAIL_LOCATION_CHANGED, LOCATION_ID, STALE_VERSION));
        verify(locationRepo, never()).flush();
        assertThat(location.getName()).isEqualTo(DEFAULT_LOCATION_NAME);
    }

    /**
     * Verifies {@code update} turns a unique-index clash on flush into {@code CONFLICT} naming the normalized name.
     */
    @Test
    void updateRefusesATakenName() {
        stubLocation();
        DataIntegrityViolationException clash = new DataIntegrityViolationException(BRANCH_NAME);
        doThrow(clash).when(locationRepo).flush();

        Throwable thrown = catchThrowable(() -> locationServiceImpl.update(edit(VERSION)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_LOCATION_NAME_TAKEN, BRANCH_NAME));
        assertThat(thrown).hasCause(clash);
    }

    /**
     * Verifies {@code update} turns a concurrent change caught on flush into {@code CONFLICT}, keeping the cause.
     */
    @Test
    void updateLosingARaceConflicts() {
        stubLocation();
        OptimisticLockingFailureException race = new OptimisticLockingFailureException(BRANCH_NAME);
        doThrow(race).when(locationRepo).flush();

        Throwable thrown = catchThrowable(() -> locationServiceImpl.update(edit(VERSION)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_LOCATION_CHANGED, LOCATION_ID, VERSION));
        assertThat(thrown).hasCause(race);
    }

    /**
     * Verifies {@code changeStatus} deactivates the location, flushes, and returns it naming the user.
     */
    @Test
    void changeStatusDeactivates() {
        stubLocation();

        StoredLocation saved = locationServiceImpl.changeStatus(statusChange(false));

        verify(locationRepo).flush();
        assertThat(saved.active()).isFalse();
        assertThat(saved.updatedBy()).isEqualTo(USER_ID);
    }

    /**
     * Verifies {@code changeStatus} to the state the location is already in returns it unchanged without a flush.
     */
    @Test
    void changeStatusToTheSameStateIsANoOp() {
        Location location = stubLocation();

        StoredLocation saved = locationServiceImpl.changeStatus(statusChange(true));

        verify(locationRepo, never()).flush();
        assertThat(saved).isEqualTo(StoredLocation.from(location));
        assertThat(saved.updatedBy()).isNull();
    }

    /**
     * Verifies {@code changeStatus} of a missing location is {@code NOT_FOUND}.
     */
    @Test
    void changeStatusOfMissingLocationIsNotFound() {
        when(locationRepo.findById(LOCATION_ID)).thenReturn(Optional.empty());

        Throwable thrown = catchThrowable(() -> locationServiceImpl.changeStatus(statusChange(false)));

        assertFailure(thrown, CommonErrorCode.NOT_FOUND, String.format(DETAIL_LOCATION_NOT_FOUND, LOCATION_ID));
    }

    /**
     * Verifies {@code changeStatus} turns a concurrent change caught on flush into {@code CONFLICT}, keeping the
     * cause.
     */
    @Test
    void changeStatusLosingARaceConflicts() {
        stubLocation();
        OptimisticLockingFailureException race = new OptimisticLockingFailureException(BRANCH_NAME);
        doThrow(race).when(locationRepo).flush();

        Throwable thrown = catchThrowable(() -> locationServiceImpl.changeStatus(statusChange(false)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_LOCATION_CHANGED, LOCATION_ID, VERSION));
        assertThat(thrown).hasCause(race);
    }

    /**
     * Stubs {@code findById} of {@code LOCATION_ID} with a new active {@code BRANCH} named
     * {@code DEFAULT_LOCATION_NAME}.
     *
     * @return the stubbed location
     */
    private Location stubLocation() {
        Location location = new Location(LOCATION_ID, NOW, Ids.newId(), BUSINESS_ID, LocationType.BRANCH,
                DEFAULT_LOCATION_NAME);
        when(locationRepo.findById(LOCATION_ID)).thenReturn(Optional.of(location));
        return location;
    }

    /**
     * Builds an edit of {@code LOCATION_ID} at {@code version} to a {@code WAREHOUSE} named {@code UNNORMALIZED_NAME}.
     *
     * @param version the version the caller read
     * @return the edit
     */
    private static LocationEdit edit(long version) {
        return new LocationEdit(LOCATION_ID, version, USER_ID, UNNORMALIZED_NAME, LocationType.WAREHOUSE);
    }

    /**
     * Builds a status change of {@code LOCATION_ID} at {@code VERSION} to {@code active}.
     *
     * @param active the state asked for
     * @return the change
     */
    private static LocationStatusChange statusChange(boolean active) {
        return new LocationStatusChange(LOCATION_ID, VERSION, USER_ID, active);
    }

    /**
     * Asserts {@code thrown} is a {@code CrateoException} with {@code errorCode} and {@code detail}.
     *
     * @param thrown    what the call threw
     * @param errorCode the expected error code
     * @param detail    the expected message
     */
    private static void assertFailure(Throwable thrown, CommonErrorCode errorCode, String detail) {
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(errorCode);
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
