package com.crateo.customer.core.service.impl;

import static com.crateo.customer.core.CustomerTestFixtures.CLOCK;
import static com.crateo.customer.core.CustomerTestFixtures.NOW;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.supplier;
import static com.crateo.customer.core.CustomerTestFixtures.supplierDetails;
import static com.crateo.customer.core.constant.SupplierConstants.DETAIL_SUPPLIER_CHANGED;
import static com.crateo.customer.core.constant.SupplierConstants.DETAIL_SUPPLIER_NAME_TAKEN;
import static com.crateo.customer.core.constant.SupplierConstants.DETAIL_SUPPLIER_NOT_FOUND;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.customer.api.dto.query.SuppliersQuery;
import com.crateo.customer.api.dto.result.SupplierSummary;
import com.crateo.customer.api.dto.result.SuppliersResult;
import com.crateo.customer.core.entity.Supplier;
import com.crateo.customer.core.model.NewSupplier;
import com.crateo.customer.core.model.StoredSupplier;
import com.crateo.customer.core.model.SupplierDetails;
import com.crateo.customer.core.model.SupplierEdit;
import com.crateo.customer.core.model.SupplierListQuery;
import com.crateo.customer.core.model.SupplierStatusChange;
import com.crateo.customer.core.repo.SupplierRepo;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.IdRange;
import com.crateo.platform.core.persistence.LikePatterns;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Limit;

/**
 * Unit tests for {@code SupplierServiceImpl}: creating, reading, listing, editing and (de)activating suppliers and
 * looking them up by ID, with their {@code NOT_FOUND} and {@code CONFLICT} cases.
 */
class SupplierServiceImplTest {

    private static final int PAGE_SIZE = 1;
    private static final long FIRST_VERSION = 0L;
    private static final long STALE_VERSION = FIRST_VERSION + 1;
    private static final String UNNORMALIZED_NAME = "  Olam \t Nigeria ";
    private static final String OTHER_NAME = "Olam Nigeria";
    private static final String NAME_PREFIX = "dan";
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID USER_ID = Ids.newId();
    private static final UUID SUPPLIER_ID = Ids.newId();

    private final SupplierRepo supplierRepo = mock(SupplierRepo.class);
    private final SupplierServiceImpl supplierServiceImpl = new SupplierServiceImpl(CLOCK, supplierRepo);

    /**
     * Verifies {@code create} saves and flushes an active supplier for the business, by the user, at {@code NOW}, and
     * returns it.
     */
    @Test
    void createSavesTheSupplier() {
        NewSupplier newSupplier = new NewSupplier(BUSINESS_ID, USER_ID, supplierDetails());

        StoredSupplier created = supplierServiceImpl.create(newSupplier);

        ArgumentCaptor<Supplier> saved = ArgumentCaptor.forClass(Supplier.class);
        verify(supplierRepo).saveAndFlush(saved.capture());
        Supplier supplier = saved.getValue();
        assertThat(supplier.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(supplier.getCreatedBy()).isEqualTo(USER_ID);
        assertThat(supplier.getCreatedAt()).isEqualTo(NOW);
        assertThat(supplier.getName()).isEqualTo(SUPPLIER_NAME);
        assertThat(supplier.isActive()).isTrue();
        assertThat(created).isEqualTo(StoredSupplier.from(supplier));
    }

    /**
     * Verifies {@code create} turns a unique-index clash into {@code CONFLICT} naming the name, keeping the cause.
     */
    @Test
    void createRefusesATakenName() {
        DataIntegrityViolationException clash = new DataIntegrityViolationException(SUPPLIER_NAME);
        when(supplierRepo.saveAndFlush(any(Supplier.class))).thenThrow(clash);
        NewSupplier newSupplier = new NewSupplier(BUSINESS_ID, USER_ID, supplierDetails());

        Throwable thrown = catchThrowable(() -> supplierServiceImpl.create(newSupplier));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_SUPPLIER_NAME_TAKEN, SUPPLIER_NAME));
        assertThat(thrown).hasCause(clash);
    }

    /**
     * Verifies {@code get} returns the stored supplier.
     */
    @Test
    void getReturnsTheSupplier() {
        Supplier supplier = stubSupplier();

        StoredSupplier found = supplierServiceImpl.get(SUPPLIER_ID);

        assertThat(found).isEqualTo(StoredSupplier.from(supplier));
    }

    /**
     * Verifies {@code get} of a supplier missing from the business is {@code NOT_FOUND}.
     */
    @Test
    void getOfMissingSupplierIsNotFound() {
        when(supplierRepo.findById(SUPPLIER_ID)).thenReturn(Optional.empty());

        Throwable thrown = catchThrowable(() -> supplierServiceImpl.get(SUPPLIER_ID));

        assertFailure(thrown, CommonErrorCode.NOT_FOUND, String.format(DETAIL_SUPPLIER_NOT_FOUND, SUPPLIER_ID));
    }

    /**
     * Verifies {@code list} asks for one row more than the page, in the cursor's range, with the state and a
     * {@code LikePatterns} pattern for the name prefix, and returns a full page with a next cursor.
     */
    @Test
    void listReturnsAPageWithFilters() {
        CursorPageRequest pageRequest = CursorPageRequest.first(PAGE_SIZE);
        IdRange range = IdCursors.bounds(pageRequest);
        List<Supplier> fetched = List.of(supplier(BUSINESS_ID), supplier(BUSINESS_ID));
        when(supplierRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()), range.lower(),
                range.upper(), true, LikePatterns.startsWith(NAME_PREFIX))).thenReturn(fetched);

        CursorPage<StoredSupplier> page =
                supplierServiceImpl.list(new SupplierListQuery(true, NAME_PREFIX, pageRequest));

        assertThat(page.items()).containsExactly(StoredSupplier.from(fetched.getFirst()));
        assertThat(page.nextCursor()).isEqualTo(IdCursors.page(fetched, pageRequest, Supplier::getId).nextCursor());
    }

    /**
     * Verifies {@code list} without filters passes {@code null} for both and returns the last page empty.
     */
    @Test
    void listWithoutFilters() {
        CursorPageRequest pageRequest = CursorPageRequest.first();
        IdRange range = IdCursors.bounds(pageRequest);
        when(supplierRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()), range.lower(),
                range.upper(), null, null)).thenReturn(List.of());

        CursorPage<StoredSupplier> page = supplierServiceImpl.list(new SupplierListQuery(null, null, pageRequest));

        assertThat(page.items()).isEmpty();
        assertThat(page.nextCursor()).isNull();
    }

    /**
     * Verifies {@code list} treats an empty or blank name prefix as no name filter.
     *
     * @param blank the prefix
     */
    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void listIgnoresABlankNamePrefix(String blank) {
        CursorPageRequest pageRequest = CursorPageRequest.first();
        IdRange range = IdCursors.bounds(pageRequest);
        when(supplierRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()), range.lower(),
                range.upper(), null, null)).thenReturn(List.of());

        CursorPage<StoredSupplier> page = supplierServiceImpl.list(new SupplierListQuery(null, blank, pageRequest));

        assertThat(page.items()).isEmpty();
    }

    /**
     * Verifies {@code update} replaces the details of the supplier at the asked version, flushes, and returns it
     * naming the user.
     */
    @Test
    void updateSavesTheChange() {
        Supplier supplier = stubSupplier();
        SupplierDetails details = new SupplierDetails(UNNORMALIZED_NAME, null, null, null, null, null);
        SupplierEdit edit = new SupplierEdit(SUPPLIER_ID, FIRST_VERSION, USER_ID, details);

        StoredSupplier saved = supplierServiceImpl.update(edit);

        verify(supplierRepo).flush();
        assertThat(saved).isEqualTo(StoredSupplier.from(supplier));
        assertThat(saved.name()).isEqualTo(OTHER_NAME);
        assertThat(saved.phone()).isNull();
        assertThat(saved.updatedBy()).isEqualTo(USER_ID);
        assertThat(saved.updatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies {@code update} of a supplier missing from the business is {@code NOT_FOUND}.
     */
    @Test
    void updateOfMissingSupplierIsNotFound() {
        when(supplierRepo.findById(SUPPLIER_ID)).thenReturn(Optional.empty());

        Throwable thrown = catchThrowable(() -> supplierServiceImpl.update(edit(FIRST_VERSION)));

        assertFailure(thrown, CommonErrorCode.NOT_FOUND, String.format(DETAIL_SUPPLIER_NOT_FOUND, SUPPLIER_ID));
    }

    /**
     * Verifies {@code update} at a version other than the stored one is {@code CONFLICT}, flushes nothing and leaves
     * the supplier as it was.
     */
    @Test
    void updateAtStaleVersionConflicts() {
        Supplier supplier = stubSupplier();

        Throwable thrown = catchThrowable(() -> supplierServiceImpl.update(edit(STALE_VERSION)));

        assertFailure(thrown, CommonErrorCode.CONFLICT,
                String.format(DETAIL_SUPPLIER_CHANGED, SUPPLIER_ID, STALE_VERSION));
        verify(supplierRepo, never()).flush();
        assertThat(supplier.getName()).isEqualTo(SUPPLIER_NAME);
    }

    /**
     * Verifies {@code update} turns a unique-index clash on flush into {@code CONFLICT} naming the new name.
     */
    @Test
    void updateRefusesATakenName() {
        stubSupplier();
        DataIntegrityViolationException clash = new DataIntegrityViolationException(OTHER_NAME);
        doThrow(clash).when(supplierRepo).flush();

        Throwable thrown = catchThrowable(() -> supplierServiceImpl.update(edit(FIRST_VERSION)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_SUPPLIER_NAME_TAKEN, OTHER_NAME));
        assertThat(thrown).hasCause(clash);
    }

    /**
     * Verifies {@code update} turns a concurrent change caught on flush into {@code CONFLICT}, keeping the cause.
     */
    @Test
    void updateLosingARaceConflicts() {
        stubSupplier();
        OptimisticLockingFailureException race = new OptimisticLockingFailureException(OTHER_NAME);
        doThrow(race).when(supplierRepo).flush();

        Throwable thrown = catchThrowable(() -> supplierServiceImpl.update(edit(FIRST_VERSION)));

        assertFailure(thrown, CommonErrorCode.CONFLICT,
                String.format(DETAIL_SUPPLIER_CHANGED, SUPPLIER_ID, FIRST_VERSION));
        assertThat(thrown).hasCause(race);
    }

    /**
     * Verifies {@code changeStatus} deactivates the supplier, flushes, and returns it naming the user.
     */
    @Test
    void changeStatusDeactivates() {
        stubSupplier();

        StoredSupplier saved = supplierServiceImpl.changeStatus(statusChange(false));

        verify(supplierRepo).flush();
        assertThat(saved.active()).isFalse();
        assertThat(saved.updatedBy()).isEqualTo(USER_ID);
    }

    /**
     * Verifies {@code changeStatus} to the state the supplier is already in returns it unchanged without a flush.
     */
    @Test
    void changeStatusToTheSameStateIsANoOp() {
        Supplier supplier = stubSupplier();

        StoredSupplier saved = supplierServiceImpl.changeStatus(statusChange(true));

        verify(supplierRepo, never()).flush();
        assertThat(saved).isEqualTo(StoredSupplier.from(supplier));
        assertThat(saved.updatedBy()).isNull();
    }

    /**
     * Verifies {@code changeStatus} of a missing supplier is {@code NOT_FOUND}.
     */
    @Test
    void changeStatusOfMissingSupplierIsNotFound() {
        when(supplierRepo.findById(SUPPLIER_ID)).thenReturn(Optional.empty());

        Throwable thrown = catchThrowable(() -> supplierServiceImpl.changeStatus(statusChange(false)));

        assertFailure(thrown, CommonErrorCode.NOT_FOUND, String.format(DETAIL_SUPPLIER_NOT_FOUND, SUPPLIER_ID));
    }

    /**
     * Verifies {@code changeStatus} at a version other than the stored one is {@code CONFLICT} and flushes nothing.
     */
    @Test
    void changeStatusAtStaleVersionConflicts() {
        Supplier supplier = stubSupplier();

        Throwable thrown = catchThrowable(() -> supplierServiceImpl.changeStatus(
                new SupplierStatusChange(SUPPLIER_ID, STALE_VERSION, USER_ID, false)));

        assertFailure(thrown, CommonErrorCode.CONFLICT,
                String.format(DETAIL_SUPPLIER_CHANGED, SUPPLIER_ID, STALE_VERSION));
        verify(supplierRepo, never()).flush();
        assertThat(supplier.isActive()).isTrue();
    }

    /**
     * Verifies {@code changeStatus} turns a concurrent change caught on flush into {@code CONFLICT}, keeping the
     * cause.
     */
    @Test
    void changeStatusLosingARaceConflicts() {
        stubSupplier();
        OptimisticLockingFailureException race = new OptimisticLockingFailureException(SUPPLIER_NAME);
        doThrow(race).when(supplierRepo).flush();

        Throwable thrown = catchThrowable(() -> supplierServiceImpl.changeStatus(statusChange(false)));

        assertFailure(thrown, CommonErrorCode.CONFLICT,
                String.format(DETAIL_SUPPLIER_CHANGED, SUPPLIER_ID, FIRST_VERSION));
        assertThat(thrown).hasCause(race);
    }

    /**
     * Verifies {@code find} passes the query's IDs to {@code findSummariesByIds} and wraps what it returns.
     */
    @Test
    void findReturnsTheMatchingSuppliers() {
        SupplierSummary summary = new SupplierSummary(SUPPLIER_ID, SUPPLIER_NAME, false);
        SuppliersQuery query = new SuppliersQuery(BUSINESS_ID, Set.of(SUPPLIER_ID, Ids.newId()));
        when(supplierRepo.findSummariesByIds(query.supplierIds())).thenReturn(List.of(summary));

        SuppliersResult result = supplierServiceImpl.find(query);

        assertThat(result.suppliers()).containsExactly(summary);
    }

    /**
     * Stubs {@code findById} of {@code SUPPLIER_ID} with a new active supplier at {@code FIRST_VERSION}.
     *
     * @return the stubbed supplier
     */
    private Supplier stubSupplier() {
        Supplier supplier = new Supplier(SUPPLIER_ID, NOW, Ids.newId(), BUSINESS_ID, supplierDetails());
        when(supplierRepo.findById(SUPPLIER_ID)).thenReturn(Optional.of(supplier));
        return supplier;
    }

    /**
     * Builds an edit of {@code SUPPLIER_ID} at {@code version} to the name {@code UNNORMALIZED_NAME}.
     *
     * @param version the version the caller read
     * @return the edit
     */
    private static SupplierEdit edit(long version) {
        SupplierDetails details = new SupplierDetails(UNNORMALIZED_NAME, null, null, null, null, null);
        return new SupplierEdit(SUPPLIER_ID, version, USER_ID, details);
    }

    /**
     * Builds a status change of {@code SUPPLIER_ID} at {@code FIRST_VERSION} to {@code active}.
     *
     * @param active the state asked for
     * @return the change
     */
    private static SupplierStatusChange statusChange(boolean active) {
        return new SupplierStatusChange(SUPPLIER_ID, FIRST_VERSION, USER_ID, active);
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
}
