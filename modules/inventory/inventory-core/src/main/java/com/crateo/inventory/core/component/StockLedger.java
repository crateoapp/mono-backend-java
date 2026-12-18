package com.crateo.inventory.core.component;

import static com.crateo.inventory.core.constant.InventoryConstants.INVENTORY_OUTBOX_WRITER;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_ALREADY_REVERSED;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_BALANCE_BUSY;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_INSUFFICIENT_STOCK;
import static com.crateo.inventory.core.constant.stock.StockConstants.NO_STOCK;
import static com.crateo.inventory.core.constant.stock.StockConstants.UX_STOCK_BALANCE_LOCATION_PRODUCT;
import static com.crateo.inventory.core.constant.stock.StockConstants.UX_STOCK_MOVEMENT_REVERSES;

import com.crateo.inventory.api.event.StockMovementPosted;
import com.crateo.inventory.core.entity.StockBalance;
import com.crateo.inventory.core.entity.StockMovement;
import com.crateo.inventory.core.model.stock.MovementDraft;
import com.crateo.inventory.core.model.stock.PostingRequest;
import com.crateo.inventory.core.model.stock.StoredMovement;
import com.crateo.inventory.core.repo.StockBalanceRepo;
import com.crateo.inventory.core.repo.StockMovementRepo;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.outbox.OutboxWriter;
import com.crateo.platform.core.outbox.VersionedEvent;
import com.crateo.platform.core.persistence.ConstraintNames;
import com.crateo.platform.core.tenant.TenantContext;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.commons.lang3.Strings;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Posts movements to the stock ledger: the only place stock changes. For a request it locks the location's balances
 * ({@code SELECT ... FOR UPDATE}), refuses any that would go below zero (negative stock is never allowed), inserts the
 * movements with the on-hand each left, updates the balances and writes a {@code StockMovementPosted} event for each
 * in one batch, all in the caller's transaction, so they commit or fail together. Two requests for one product at one
 * location run one after the other. Costs are the caller's: the ledger stores what it is given.
 *
 * <p>{@code @Validated}: Spring checks the method constraints through a proxy, so this stays a plain non-final class.
 */
@Component
@Validated
public class StockLedger {

    private static final Logger log = LoggerFactory.getLogger(StockLedger.class);

    private final Clock clock;
    private final StockBalanceRepo stockBalanceRepo;
    private final StockMovementRepo stockMovementRepo;
    private final OutboxWriter outboxWriter;

    /**
     * Creates the ledger.
     *
     * @param clock             the clock that stamps each movement
     * @param stockBalanceRepo  the balance rows
     * @param stockMovementRepo the ledger rows
     * @param outboxWriter      the inventory module's outbox
     */
    public StockLedger(
            Clock clock,
            StockBalanceRepo stockBalanceRepo,
            StockMovementRepo stockMovementRepo,
            @Qualifier(INVENTORY_OUTBOX_WRITER) OutboxWriter outboxWriter
    ) {
        this.clock = clock;
        this.stockBalanceRepo = stockBalanceRepo;
        this.stockMovementRepo = stockMovementRepo;
        this.outboxWriter = outboxWriter;
    }

    /**
     * Posts {@code request}'s movements, at most one per product and one reversal, in the caller's
     * {@code @InventoryTransactional} transaction, which must run in a tenant scope. One query locks the balances and
     * one flush writes; a product with no balance yet gets one.
     *
     * @param request the location, user, key and movements
     * @return the stored movements, in the order of {@code request.drafts()}
     * @throws ConstraintViolationException when {@code request} is null or invalid
     * @throws CrateoException              with {@code COMMON_CONFLICT} when a product would go below zero, a movement
     *                                      was reversed already, or another request created a balance first
     */
    public @NonNull List<StoredMovement> post(@NotNull @Valid PostingRequest request) {
        UUID businessId = TenantContext.current().value();
        Map<UUID, StockBalance> balances = lockBalances(request, businessId);
        Instant now = clock.instant();
        List<StockMovement> movements = request.drafts().stream()
                .map(draft -> movementOf(draft, balances.get(draft.productId()), request, businessId, now))
                .toList();
        stockMovementRepo.saveAll(movements);
        flush(request);
        writeEvents(movements, balances, businessId);
        log.info("Posted {} stock movements at location {} by user {}", movements.size(), request.locationId(),
                request.userId());
        return movements.stream().map(StoredMovement::from).toList();
    }

    /**
     * Locks the balances of {@code request}'s products at its location, creating those that don't exist yet.
     *
     * @param request    the request
     * @param businessId the tenant
     * @return every product's balance, by product
     */
    private Map<UUID, StockBalance> lockBalances(PostingRequest request, UUID businessId) {
        List<UUID> productIds = request.drafts().stream().map(MovementDraft::productId).toList();
        Map<UUID, StockBalance> balances = stockBalanceRepo.lockAt(request.locationId(), productIds).stream()
                .collect(Collectors.toMap(StockBalance::getProductId, Function.identity()));
        List<StockBalance> missingBalances = productIds.stream()
                .filter(productId -> !balances.containsKey(productId))
                .map(productId -> new StockBalance(Ids.newId(), businessId, request.locationId(), productId))
                .toList();
        stockBalanceRepo.saveAll(missingBalances)
                .forEach(balance -> balances.put(balance.getProductId(), balance));
        return balances;
    }

    /**
     * Applies {@code draft} to {@code balance} and builds the ledger row it leaves.
     *
     * @param draft      the movement
     * @param balance    the product's locked balance
     * @param request    the request
     * @param businessId the tenant
     * @param now        the posting time
     * @return the row, not yet saved
     * @throws CrateoException with {@code COMMON_CONFLICT} when the balance would go below zero
     */
    private StockMovement movementOf(
            MovementDraft draft,
            StockBalance balance,
            PostingRequest request,
            UUID businessId,
            Instant now
    ) {
        long after = Math.addExact(balance.getOnHand(), draft.qtyBase());
        if (after < NO_STOCK) {
            throw new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_INSUFFICIENT_STOCK,
                    balance.getOnHand(), draft.productId(), request.locationId(), -after));
        }
        balance.apply(draft.qtyBase());
        return new StockMovement(Ids.newId(), businessId, request, draft, after, now);
    }

    /**
     * Writes the pending inserts and updates, so a clash with a concurrent request shows now, not at commit.
     *
     * @param request the request, for the error message
     * @throws CrateoException with {@code COMMON_CONFLICT} when a movement was reversed already or another request
     *                         created a balance first
     */
    private void flush(PostingRequest request) {
        try {
            stockMovementRepo.flush();
        } catch (DataIntegrityViolationException e) {
            String constraint = ConstraintNames.of(e).orElse("");
            if (Strings.CI.endsWith(constraint, UX_STOCK_MOVEMENT_REVERSES)) {
                throw new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_ALREADY_REVERSED,
                        reversedMovementId(request).orElseThrow(() -> e)), e);
            }
            if (Strings.CI.endsWith(constraint, UX_STOCK_BALANCE_LOCATION_PRODUCT)) {
                throw new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_BALANCE_BUSY,
                        request.locationId()), e);
            }
            throw e;
        }
    }

    /**
     * Returns the movement {@code request} reverses. A request holds at most one reversal, so a clash on the reversal
     * index can only be this one.
     *
     * @param request the request
     * @return the reversed movement, or empty when no draft reverses one
     */
    private static Optional<UUID> reversedMovementId(PostingRequest request) {
        return request.drafts().stream().map(MovementDraft::reversesId).filter(Objects::nonNull).findFirst();
    }

    /**
     * Writes a {@code StockMovementPosted} event for each of {@code movements} in one batch, each versioned by the
     * balance it changed.
     *
     * @param movements  the posted movements
     * @param balances   the balances they changed, by product, already flushed
     * @param businessId the tenant
     */
    private void writeEvents(List<StockMovement> movements, Map<UUID, StockBalance> balances, UUID businessId) {
        outboxWriter.writeAll(movements.stream()
                .map(movement -> new VersionedEvent(
                        new StockMovementPosted(businessId, movement.getLocationId(), movement.getProductId(),
                                movement.getId(), movement.getType().name(), movement.getQtyBase(),
                                movement.getBalanceAfter()),
                        balances.get(movement.getProductId()).getVersion()))
                .toList());
    }
}
