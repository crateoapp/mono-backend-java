package com.crateo.order.core.repo;

import static com.crateo.order.core.OrderTestFixtures.CURRENCY;
import static com.crateo.order.core.OrderTestFixtures.NET_MINOR;
import static com.crateo.order.core.OrderTestFixtures.NOTES;
import static com.crateo.order.core.OrderTestFixtures.NOW;
import static com.crateo.order.core.OrderTestFixtures.PO_NUMBER;
import static com.crateo.order.core.OrderTestFixtures.SUPPLIER_NAME;
import static com.crateo.order.core.OrderTestFixtures.VAT_MINOR;
import static com.crateo.order.core.OrderTestFixtures.draft;
import static com.crateo.order.core.OrderTestFixtures.resolvedLine;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.order.core.entity.PurchaseOrder;
import com.crateo.order.core.entity.PurchaseOrderLine;
import com.crateo.order.core.enums.PurchaseOrderStatus;
import com.crateo.order.core.model.PurchaseOrderDraft;
import com.crateo.order.core.model.PurchaseOrderListQuery;
import com.crateo.order.core.repo.specs.PurchaseOrderSpecs;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import com.crateo.platform.contracts.tax.VatClass;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.IdRange;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs {@code PurchaseOrderRepo} against the real order schema: the round trip with its lines, tenant isolation, the
 * per-business unique number, replacing a draft's lines, and the list page with each filter and the cursor. Starting
 * the database also validates the entity mappings against changeSet {@code order-001-create-purchase-order}.
 */
@Tag(INTEGRATION)
class PurchaseOrderRepoIntegrationTest {

    private static final Instant LATER = NOW.plusSeconds(60);
    private static final Instant LATEST = NOW.plusSeconds(120);
    private static final int PAGE_SIZE = 10;
    private static final int SMALL_PAGE_SIZE = 2;

    private final ModuleDatabase moduleDatabase = OrderDatabase.get();
    private final PurchaseOrderRepo purchaseOrderRepo = moduleDatabase.repository(PurchaseOrderRepo.class);

    private final UUID businessId = Ids.newId();
    private final UUID otherBusinessId = Ids.newId();
    private final UUID userId = Ids.newId();
    private final UUID supplierId = Ids.newId();

    /**
     * Empties the order tables, so each test starts from a known state.
     */
    @BeforeEach
    void emptyTables() {
        moduleDatabase.deleteAll();
    }

    /**
     * Verifies an order saved in its business's scope reads back with every column and its lines intact.
     */
    @Test
    void saveRoundTripsWithItsLines() {
        PurchaseOrder saved = save(businessId, order(businessId, PO_NUMBER, NOW));

        PurchaseOrder found = load(businessId, saved.getId());

        assertThat(found.getBusinessId()).isEqualTo(businessId);
        assertThat(found.getPoNumber()).isEqualTo(PO_NUMBER);
        assertThat(found.getSupplierId()).isEqualTo(supplierId);
        assertThat(found.getSupplierName()).isEqualTo(SUPPLIER_NAME);
        assertThat(found.getStatus()).isEqualTo(PurchaseOrderStatus.DRAFT);
        assertThat(found.getCurrency()).isEqualTo(CURRENCY);
        assertThat(found.getNotes()).isEqualTo(NOTES);
        assertThat(found.getSubtotalMinor()).isEqualTo(NET_MINOR);
        assertThat(found.getVatMinor()).isEqualTo(VAT_MINOR);
        assertThat(found.getTotalMinor()).isEqualTo(NET_MINOR + VAT_MINOR);
        assertThat(found.getSentAt()).isNull();
        assertThat(found.getCancelledAt()).isNull();
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
        assertThat(found.getVersion()).isZero();
        assertThat(found.getLines()).hasSize(1);
        PurchaseOrderLine line = found.getLines().getFirst();
        assertThat(line.getLineNo()).isEqualTo(1);
        assertThat(line.getVatClass()).isEqualTo(VatClass.STANDARD);
        assertThat(line.getNetMinor()).isEqualTo(NET_MINOR);
        assertThat(line.getVatMinor()).isEqualTo(VAT_MINOR);
    }

    /**
     * Verifies a tenant scope sees only its own business's orders, by ID and in a listing.
     */
    @Test
    void tenantScopeSeesOnlyItsBusiness() {
        PurchaseOrder mine = save(businessId, order(businessId, PO_NUMBER, NOW));
        PurchaseOrder theirs = save(otherBusinessId, order(otherBusinessId, PO_NUMBER, NOW));

        Optional<PurchaseOrder> other = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> purchaseOrderRepo.findWithLinesById(theirs.getId()));
        List<PurchaseOrder> all = moduleDatabase.inTransaction(TenantId.of(businessId), purchaseOrderRepo::findAll);

        assertThat(other).isEmpty();
        assertThat(all).extracting(PurchaseOrder::getId).containsExactly(mine.getId());
    }

    /**
     * Verifies two businesses may use the same number, but one business can't use a number twice.
     */
    @Test
    void numberIsUniquePerBusiness() {
        save(businessId, order(businessId, PO_NUMBER, NOW));
        save(otherBusinessId, order(otherBusinessId, PO_NUMBER, NOW));

        Throwable thrown = catchThrowable(() -> save(businessId, order(businessId, PO_NUMBER, LATER)));

        assertThat(thrown).hasRootCauseInstanceOf(SQLIntegrityConstraintViolationException.class);
    }

    /**
     * Verifies replacing a draft's lines deletes the old ones, inserts the new ones, and moves the version on.
     */
    @Test
    void replacingADraftSwapsItsLines() {
        PurchaseOrder saved = save(businessId, order(businessId, PO_NUMBER, NOW));
        UUID oldLineId = saved.getLines().getFirst().getId();
        PurchaseOrderDraft replacement = new PurchaseOrderDraft(supplierId, SUPPLIER_NAME, null,
                List.of(resolvedLine(VatClass.EXEMPT), resolvedLine(VatClass.STANDARD)));

        moduleDatabase.inTransaction(TenantId.of(businessId), () -> {
            PurchaseOrder found = purchaseOrderRepo.findWithLinesById(saved.getId()).orElseThrow();
            found.replaceDraft(replacement, userId, LATER);
            purchaseOrderRepo.flush();
            return found;
        });

        PurchaseOrder reloaded = load(businessId, saved.getId());
        assertThat(reloaded.getVersion()).isEqualTo(1L);
        assertThat(reloaded.getNotes()).isNull();
        assertThat(reloaded.getLines()).hasSize(2).extracting(PurchaseOrderLine::getId).doesNotContain(oldLineId);
        assertThat(reloaded.getLines()).extracting(PurchaseOrderLine::getLineNo).containsExactly(1, 2);
    }

    /**
     * Verifies a send and a cancel are stored with their times and status.
     */
    @Test
    void storesTheStatusChanges() {
        PurchaseOrder sent = save(businessId, order(businessId, "PO-000001", NOW));
        PurchaseOrder cancelled = save(businessId, order(businessId, "PO-000002", NOW));

        moduleDatabase.inTransaction(TenantId.of(businessId), () -> {
            purchaseOrderRepo.findWithLinesById(sent.getId()).orElseThrow().send(userId, LATER);
            purchaseOrderRepo.findWithLinesById(cancelled.getId()).orElseThrow().cancel(userId, LATEST);
            return purchaseOrderRepo.findAll();
        });

        assertThat(load(businessId, sent.getId()).getStatus()).isEqualTo(PurchaseOrderStatus.SENT);
        assertThat(load(businessId, sent.getId()).getSentAt()).isEqualTo(LATER);
        assertThat(load(businessId, cancelled.getId()).getStatus()).isEqualTo(PurchaseOrderStatus.CANCELLED);
        assertThat(load(businessId, cancelled.getId()).getCancelledAt()).isEqualTo(LATEST);
    }

    /**
     * Verifies the list page applies each filter alone and together, and ignores a filter left {@code null}.
     */
    @Test
    void listFiltersApply() {
        UUID otherSupplier = Ids.newId();
        PurchaseOrder first = save(businessId, order(businessId, "PO-000001", NOW));
        PurchaseOrder second = save(businessId, order(businessId, "PO-000002", LATER, otherSupplier));
        PurchaseOrder third = save(businessId, order(businessId, "PO-000003", LATEST));
        moduleDatabase.inTransaction(TenantId.of(businessId), () -> {
            purchaseOrderRepo.findWithLinesById(second.getId()).orElseThrow().send(userId, LATER);
            return purchaseOrderRepo.findAll();
        });

        assertThat(page(null, null, null, null)).containsExactlyElementsOf(byId(first, second, third));
        assertThat(page(PurchaseOrderStatus.SENT, null, null, null)).containsExactly(second.getId());
        assertThat(page(null, otherSupplier, null, null)).containsExactly(second.getId());
        assertThat(page(null, null, LATER, null)).containsExactlyElementsOf(byId(second, third));
        assertThat(page(null, null, null, LATER)).containsExactly(first.getId());
        assertThat(page(PurchaseOrderStatus.DRAFT, supplierId, NOW, LATEST)).containsExactly(first.getId());
        assertThat(page(PurchaseOrderStatus.CANCELLED, null, null, null)).isEmpty();
    }

    /**
     * Verifies the list pages by ID, newest first by default and oldest first on request, with a cursor that continues after the last row, and no cursor
     * on the last page.
     */
    @Test
    void listPagesWithACursor() {
        List<UUID> ids = byId(save(businessId, order(businessId, "PO-000001", NOW)),
                save(businessId, order(businessId, "PO-000002", NOW)),
                save(businessId, order(businessId, "PO-000003", NOW)));

        CursorPage<UUID> firstPage = pageOf(CursorPageRequest.first(SMALL_PAGE_SIZE));
        CursorPage<UUID> secondPage = pageOf(CursorPageRequest.after(firstPage.nextCursor(), SMALL_PAGE_SIZE));
        CursorPage<UUID> ascending = pageOf(CursorPageRequest.of(null, SMALL_PAGE_SIZE, SortDirection.ASC));

        assertThat(firstPage.items()).containsExactly(ids.get(0), ids.get(1));
        assertThat(firstPage.nextCursor()).isNotNull();
        assertThat(secondPage.items()).containsExactly(ids.get(2));
        assertThat(secondPage.nextCursor()).isNull();
        assertThat(ascending.items()).containsExactly(ids.get(2), ids.get(1));
    }

    /**
     * Returns the IDs of one unfiltered-or-filtered first page, in order.
     *
     * @param status        the status filter, or {@code null}
     * @param supplier      the supplier filter, or {@code null}
     * @param createdFrom   the lower time limit, or {@code null}
     * @param createdBefore the upper time limit, or {@code null}
     * @return the IDs
     */
    private List<UUID> page(PurchaseOrderStatus status, UUID supplier, Instant createdFrom, Instant createdBefore) {
        CursorPageRequest request = CursorPageRequest.first(PAGE_SIZE);
        return pageOf(request, new PurchaseOrderListQuery(status, supplier, createdFrom, createdBefore, request))
                .items();
    }

    /**
     * Reads one page of the business's orders for {@code request}, without filters.
     *
     * @param request the page asked for
     * @return the page of IDs
     */
    private CursorPage<UUID> pageOf(CursorPageRequest request) {
        return pageOf(request, new PurchaseOrderListQuery(null, null, null, null, request));
    }

    /**
     * Reads one page of the business's orders for {@code query}, the way the store does.
     *
     * @param request the page asked for
     * @param query   the filters
     * @return the page of IDs
     */
    private CursorPage<UUID> pageOf(CursorPageRequest request, PurchaseOrderListQuery query) {
        IdRange range = IdCursors.bounds(request);
        List<PurchaseOrder> fetched = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> purchaseOrderRepo.findBy(PurchaseOrderSpecs.page(range, query), page -> page
                        .sortBy(IdCursors.sort(request))
                        .limit(request.fetchSize())
                        .all()));
        CursorPage<PurchaseOrder> rows = IdCursors.page(fetched, request, PurchaseOrder::getId);
        return CursorPage.of(rows.items().stream().map(PurchaseOrder::getId).toList(), rows.nextCursor());
    }

    /**
     * Builds a draft order of {@code business} to {@code supplierId}.
     *
     * @param business the business
     * @param number   the order number
     * @param at       the creation time
     * @return the order
     */
    private PurchaseOrder order(UUID business, String number, Instant at) {
        return order(business, number, at, supplierId);
    }

    /**
     * Builds a draft order of {@code business} to {@code supplier}.
     *
     * @param business the business
     * @param number   the order number
     * @param at       the creation time
     * @param supplier the supplier
     * @return the order
     */
    private PurchaseOrder order(UUID business, String number, Instant at, UUID supplier) {
        return new PurchaseOrder(Ids.newId(), at, userId, business, number, CURRENCY, draft(supplier));
    }

    /**
     * Saves {@code order} in {@code scope}'s tenant scope.
     *
     * @param scope the business whose scope to save in
     * @param order the order
     * @return the saved order
     */
    private PurchaseOrder save(UUID scope, PurchaseOrder order) {
        return moduleDatabase.inTransaction(TenantId.of(scope), () -> purchaseOrderRepo.saveAndFlush(order));
    }

    /**
     * Reads order {@code id} with its lines in {@code scope}'s tenant scope.
     *
     * @param scope the business whose scope to read in
     * @param id    the order
     * @return the order, its lines loaded
     */
    private PurchaseOrder load(UUID scope, UUID id) {
        return moduleDatabase.inTransaction(TenantId.of(scope),
                () -> purchaseOrderRepo.findWithLinesById(id).orElseThrow());
    }

    /**
     * Returns the IDs of {@code orders} in descending ID order, the default order a list page returns them in.
     *
     * @param orders the saved orders
     * @return their IDs, newest first
     */
    private static List<UUID> byId(PurchaseOrder... orders) {
        return Stream.of(orders).map(PurchaseOrder::getId).sorted(Comparator.reverseOrder()).toList();
    }
}
