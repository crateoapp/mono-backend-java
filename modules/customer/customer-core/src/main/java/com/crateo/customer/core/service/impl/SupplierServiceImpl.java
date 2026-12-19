package com.crateo.customer.core.service.impl;

import static com.crateo.customer.core.constant.SupplierConstants.DETAIL_SUPPLIER_CHANGED;
import static com.crateo.customer.core.constant.SupplierConstants.DETAIL_SUPPLIER_NAME_TAKEN;
import static com.crateo.customer.core.constant.SupplierConstants.DETAIL_SUPPLIER_NOT_FOUND;

import com.crateo.customer.api.dto.query.SuppliersQuery;
import com.crateo.customer.api.dto.result.SuppliersResult;
import com.crateo.customer.core.config.CustomerTransactional;
import com.crateo.customer.core.entity.Supplier;
import com.crateo.customer.core.model.NewSupplier;
import com.crateo.customer.core.model.StoredSupplier;
import com.crateo.customer.core.model.SupplierDetails;
import com.crateo.customer.core.model.SupplierEdit;
import com.crateo.customer.core.model.SupplierListQuery;
import com.crateo.customer.core.model.SupplierStatusChange;
import com.crateo.customer.core.repo.SupplierRepo;
import com.crateo.customer.core.service.SupplierService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.IdRange;
import com.crateo.platform.core.persistence.LikePatterns;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * The {@code SupplierService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class SupplierServiceImpl implements SupplierService {

    private static final Logger log = LoggerFactory.getLogger(SupplierServiceImpl.class);

    private final Clock clock;
    private final SupplierRepo supplierRepo;

    /**
     * Creates the service.
     *
     * @param clock        the clock that stamps each supplier
     * @param supplierRepo the supplier rows
     */
    public SupplierServiceImpl(Clock clock, SupplierRepo supplierRepo) {
        this.clock = clock;
        this.supplierRepo = supplierRepo;
    }

    @Override
    @CustomerTransactional
    public StoredSupplier create(NewSupplier newSupplier) {
        UUID supplierId = Ids.newId();
        SupplierDetails details = newSupplier.details();
        Supplier supplier = new Supplier(supplierId, clock.instant(), newSupplier.createdBy(),
                newSupplier.businessId(), details);
        try {
            supplierRepo.saveAndFlush(supplier);
        } catch (DataIntegrityViolationException e) {
            throw nameTaken(details.name(), e);
        }
        log.info("Created supplier {} ({}) for business {} by user {}", supplierId, details.name(),
                newSupplier.businessId(), newSupplier.createdBy());
        return StoredSupplier.from(supplier);
    }

    @Override
    @CustomerTransactional(readOnly = true)
    public StoredSupplier get(UUID supplierId) {
        return supplierRepo.findById(supplierId).map(StoredSupplier::from)
                .orElseThrow(() -> notFound(supplierId));
    }

    @Override
    @CustomerTransactional(readOnly = true)
    public CursorPage<StoredSupplier> list(SupplierListQuery query) {
        CursorPageRequest pageRequest = query.pageRequest();
        IdRange range = IdCursors.bounds(pageRequest);
        String namePattern = StringUtils.isBlank(query.namePrefix()) ? null
                : LikePatterns.startsWith(query.namePrefix());
        List<Supplier> fetched = supplierRepo.findPage(IdCursors.sort(pageRequest), Limit.of(pageRequest.fetchSize()),
                range.lower(), range.upper(), query.active(), namePattern);
        CursorPage<Supplier> rows = IdCursors.page(fetched, pageRequest, Supplier::getId);
        return CursorPage.of(rows.items().stream().map(StoredSupplier::from).toList(), rows.nextCursor());
    }

    @Override
    @CustomerTransactional
    public StoredSupplier update(SupplierEdit edit) {
        Supplier supplier = currentAt(edit.supplierId(), edit.version());
        supplier.changeDetails(edit.details(), edit.updatedBy(), clock.instant());
        try {
            supplierRepo.flush();
        } catch (DataIntegrityViolationException e) {
            throw nameTaken(edit.details().name(), e);
        } catch (OptimisticLockingFailureException e) {
            throw changed(edit.supplierId(), edit.version(), e);
        }
        log.info("Saved supplier {} ({}) as version {} by user {}", edit.supplierId(), edit.details().name(),
                supplier.getVersion(), edit.updatedBy());
        return StoredSupplier.from(supplier);
    }

    @Override
    @CustomerTransactional
    public StoredSupplier changeStatus(SupplierStatusChange change) {
        UUID supplierId = change.supplierId();
        Supplier supplier = currentAt(supplierId, change.version());
        if (supplier.isActive() == change.active()) {
            return StoredSupplier.from(supplier);
        }
        supplier.changeActive(change.active(), change.updatedBy(), clock.instant());
        try {
            supplierRepo.flush();
        } catch (OptimisticLockingFailureException e) {
            throw changed(supplierId, change.version(), e);
        }
        log.info("Set supplier {} ({}) active={} as version {} by user {}", supplierId, supplier.getName(),
                change.active(), supplier.getVersion(), change.updatedBy());
        return StoredSupplier.from(supplier);
    }

    @Override
    @CustomerTransactional(readOnly = true)
    public SuppliersResult find(SuppliersQuery query) {
        return new SuppliersResult(supplierRepo.findSummariesByIds(query.supplierIds()));
    }

    /**
     * Reads supplier {@code supplierId} of the current tenant, refusing it unless still at {@code version}.
     *
     * @param supplierId the supplier
     * @param version    the version the caller read
     * @return the supplier
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when the tenant has no such supplier; with
     *                         {@code COMMON_CONFLICT} when its version differs
     */
    private Supplier currentAt(UUID supplierId, long version) {
        Supplier supplier = supplierRepo.findById(supplierId).orElseThrow(() -> notFound(supplierId));
        if (supplier.getVersion() != version) {
            throw changed(supplierId, version, null);
        }
        return supplier;
    }

    /**
     * Returns the error for a supplier the current tenant does not have.
     *
     * @param supplierId the supplier asked for
     * @return the {@code COMMON_NOT_FOUND} error
     */
    private static CrateoException notFound(UUID supplierId) {
        return new CrateoException(CommonErrorCode.NOT_FOUND, String.format(DETAIL_SUPPLIER_NOT_FOUND, supplierId));
    }

    /**
     * Returns the error for a change made on top of an older version.
     *
     * @param supplierId the supplier
     * @param version    the version the caller read
     * @param cause      the optimistic-lock failure, if one showed it
     * @return the {@code COMMON_CONFLICT} error
     */
    private static CrateoException changed(UUID supplierId, long version, @Nullable Throwable cause) {
        return new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_SUPPLIER_CHANGED, supplierId,
                version), cause);
    }

    /**
     * Returns the error for a name another of the business's suppliers has, which the unique index refused.
     *
     * @param name  the name
     * @param cause the constraint violation
     * @return the {@code COMMON_CONFLICT} error
     */
    private static CrateoException nameTaken(String name, Throwable cause) {
        return new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_SUPPLIER_NAME_TAKEN, name), cause);
    }
}
