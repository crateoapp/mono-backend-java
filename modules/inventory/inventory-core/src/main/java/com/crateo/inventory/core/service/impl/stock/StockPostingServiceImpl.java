package com.crateo.inventory.core.service.impl.stock;

import static com.crateo.inventory.core.constant.InventoryConstants.INVENTORY_COMMAND_IDEMPOTENCY;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PRODUCT_NOT_FOUND;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_LOCATION_NOT_ACTIVE;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_MOVEMENT_NOT_FOUND;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_NOT_REVERSIBLE;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_STOCK_HISTORY_EXISTS;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_PRODUCT_REPEATED;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_QTY_TOO_LARGE;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_UNIT_NOT_ACTIVE;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_BASE_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MIN_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.NO_STOCK;
import static com.crateo.inventory.core.constant.stock.StockConstants.OPERATION_POST_ADJUSTMENT;
import static com.crateo.inventory.core.constant.stock.StockConstants.OPERATION_POST_OPENING;
import static com.crateo.inventory.core.constant.stock.StockConstants.OPERATION_POST_WRITE_OFF;
import static com.crateo.inventory.core.constant.stock.StockConstants.OPERATION_REVERSE_MOVEMENT;

import com.crateo.inventory.core.component.ProductLoader;
import com.crateo.inventory.core.component.StockLedger;
import com.crateo.inventory.core.config.InventoryTransactional;
import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.entity.ProductUnit;
import com.crateo.inventory.core.entity.StockMovement;
import com.crateo.inventory.core.enums.MovementType;
import com.crateo.inventory.core.model.stock.MovementDraft;
import com.crateo.inventory.core.model.stock.OpeningCommand;
import com.crateo.inventory.core.model.stock.OpeningLine;
import com.crateo.inventory.core.model.stock.PostedMovements;
import com.crateo.inventory.core.model.stock.PostingRequest;
import com.crateo.inventory.core.model.stock.ProductOnHandView;
import com.crateo.inventory.core.model.stock.ReversalCommand;
import com.crateo.inventory.core.model.stock.StockChange;
import com.crateo.inventory.core.repo.LocationRepo;
import com.crateo.inventory.core.repo.ProductRepo;
import com.crateo.inventory.core.repo.StockBalanceRepo;
import com.crateo.inventory.core.repo.StockMovementRepo;
import com.crateo.inventory.core.service.stock.StockPostingService;
import com.crateo.inventory.core.util.StockCosting;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * The {@code StockPostingService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class StockPostingServiceImpl implements StockPostingService {

    /** The movement types a reversal can undo. */
    private static final Set<MovementType> REVERSIBLE = EnumSet.of(MovementType.ADJUSTMENT, MovementType.WRITE_OFF);

    private final Clock clock;
    private final LocationRepo locationRepo;
    private final ProductRepo productRepo;
    private final StockBalanceRepo stockBalanceRepo;
    private final StockMovementRepo stockMovementRepo;
    private final ProductLoader productLoader;
    private final StockLedger stockLedger;
    private final CommandIdempotency commandIdempotency;

    /**
     * Creates the service.
     *
     * @param clock              the clock that stamps each average-cost change
     * @param locationRepo       the location rows
     * @param productRepo        the product rows
     * @param stockBalanceRepo   the balance rows
     * @param stockMovementRepo  the ledger rows
     * @param productLoader      loads one product with its units
     * @param stockLedger        posts the movements
     * @param commandIdempotency the inventory module's command idempotency
     */
    public StockPostingServiceImpl(
            Clock clock,
            LocationRepo locationRepo,
            ProductRepo productRepo,
            StockBalanceRepo stockBalanceRepo,
            StockMovementRepo stockMovementRepo,
            ProductLoader productLoader,
            StockLedger stockLedger,
            @Qualifier(INVENTORY_COMMAND_IDEMPOTENCY) CommandIdempotency commandIdempotency
    ) {
        this.clock = clock;
        this.locationRepo = locationRepo;
        this.productRepo = productRepo;
        this.stockBalanceRepo = stockBalanceRepo;
        this.stockMovementRepo = stockMovementRepo;
        this.productLoader = productLoader;
        this.stockLedger = stockLedger;
        this.commandIdempotency = commandIdempotency;
    }

    @Override
    @InventoryTransactional
    public PostedMovements openStock(OpeningCommand command) {
        return commandIdempotency.call(OPERATION_POST_OPENING, command.idempotencyKey(), command,
                PostedMovements.class, () -> {
                    List<UUID> productIds = distinctProductIds(command.lines());
                    requireActiveLocation(command.locationId());
                    Map<UUID, Product> products = lockProducts(productIds);
                    requireNoStockHistory(command.locationId(), productIds);
                    Map<UUID, Long> onHand = stockBalanceRepo.sumOnHand(productIds).stream()
                            .collect(Collectors.toMap(ProductOnHandView::getProductId, ProductOnHandView::getOnHand));
                    Instant now = clock.instant();
                    List<MovementDraft> drafts = command.lines().stream()
                            .map(line -> openingDraft(line, products.get(line.productId()), onHand, command, now))
                            .toList();
                    return post(command.locationId(), command.userId(), command.idempotencyKey(), drafts);
                });
    }

    @Override
    @InventoryTransactional
    public PostedMovements adjust(StockChange change) {
        return postChange(OPERATION_POST_ADJUSTMENT, MovementType.ADJUSTMENT, change, change.qty());
    }

    @Override
    @InventoryTransactional
    public PostedMovements writeOff(StockChange change) {
        Guards.requireAtLeast(change.qty(), MIN_QTY, FIELD_QTY);
        return postChange(OPERATION_POST_WRITE_OFF, MovementType.WRITE_OFF, change, -change.qty());
    }

    @Override
    @InventoryTransactional
    public PostedMovements reverse(ReversalCommand command) {
        return commandIdempotency.call(OPERATION_REVERSE_MOVEMENT, command.idempotencyKey(), command,
                PostedMovements.class, () -> {
                    StockMovement original = stockMovementRepo.findById(command.movementId())
                            .filter(movement -> movement.getLocationId().equals(command.locationId()))
                            .orElseThrow(() -> new CrateoException(CommonErrorCode.NOT_FOUND, String.format(
                                    DETAIL_MOVEMENT_NOT_FOUND, command.movementId(), command.locationId())));
                    if (!REVERSIBLE.contains(original.getType())) {
                        throw new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_NOT_REVERSIBLE,
                                original.getType()));
                    }
                    MovementDraft draft = new MovementDraft(original.getProductId(), MovementType.REVERSAL,
                            -original.getQtyBase(), original.getEnteredUnitId(), -original.getEnteredQty(),
                            original.getUnitCost(), command.reason(), original.getId());
                    return post(command.locationId(), command.userId(), command.idempotencyKey(), List.of(draft));
                });
    }

    /**
     * Posts one adjustment or write-off once per request key: checks the location, reads the product, converts the
     * quantity to base units and values it at the product's average cost.
     *
     * @param operation the idempotent operation
     * @param type      the movement type
     * @param change    the request
     * @param signedQty the signed quantity in {@code change.unitId()}
     * @return the posted movement
     */
    private PostedMovements postChange(String operation, MovementType type, StockChange change, long signedQty) {
        return commandIdempotency.call(operation, change.idempotencyKey(), change, PostedMovements.class, () -> {
            requireActiveLocation(change.locationId());
            Product product = productLoader.get(change.productId());
            ProductUnit unit = requireUnit(product, change.unitId());
            MovementDraft draft = new MovementDraft(product.getId(), type, baseQtyOf(product, unit, signedQty),
                    unit.getId(), signedQty, product.getAvgCost(), change.reason(), null);
            return post(change.locationId(), change.userId(), change.idempotencyKey(), List.of(draft));
        });
    }

    /**
     * Builds the opening movement of {@code line} and moves the product's average cost to the weighted average of the
     * stock held at every location and this count.
     *
     * @param line    the line
     * @param product the product, locked
     * @param onHand  the on-hand over every location, by product; a product with none is absent
     * @param command the request
     * @param now     the change time
     * @return the movement to post, valued at the line's cost per base unit
     */
    private MovementDraft openingDraft(
            OpeningLine line,
            Product product,
            Map<UUID, Long> onHand,
            OpeningCommand command,
            Instant now
    ) {
        ProductUnit unit = requireUnit(product, line.unitId());
        long qtyBase = baseQtyOf(product, unit, line.qty());
        BigDecimal unitCost = StockCosting.perBaseUnit(line.unitCost(), unit.getBaseQty());
        product.changeAverageCost(StockCosting.blend(onHand.getOrDefault(product.getId(), NO_STOCK),
                product.getAvgCost(), qtyBase, unitCost), command.userId(), now);
        return new MovementDraft(product.getId(), MovementType.OPENING, qtyBase, unit.getId(), line.qty(), unitCost,
                null, null);
    }

    /**
     * Hands {@code drafts} to the ledger and wraps the stored movements.
     *
     * @param locationId     the location
     * @param userId         the user
     * @param idempotencyKey the request's key
     * @param drafts         the movements
     * @return the posted movements
     */
    private PostedMovements post(
            UUID locationId,
            UUID userId,
            IdempotencyKey idempotencyKey,
            List<MovementDraft> drafts
    ) {
        return new PostedMovements(stockLedger.post(new PostingRequest(locationId, userId, idempotencyKey, drafts)));
    }

    /**
     * Returns the IDs of {@code lines}' products, refusing a product on two lines. O(n).
     *
     * @param lines the lines
     * @return the product IDs, in the order of the lines
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a product is on two lines
     */
    private static List<UUID> distinctProductIds(List<OpeningLine> lines) {
        Set<UUID> seen = new HashSet<>();
        lines.forEach(line -> {
            if (!seen.add(line.productId())) {
                throw new CrateoException(CommonErrorCode.VALIDATION_FAILED, String.format(DETAIL_PRODUCT_REPEATED,
                        line.productId()));
            }
        });
        return lines.stream().map(OpeningLine::productId).toList();
    }

    /**
     * Checks that {@code locationId} is an active location of the current tenant.
     *
     * @param locationId the location
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when it is missing or inactive
     */
    private void requireActiveLocation(UUID locationId) {
        locationRepo.findActiveStatus(locationId).filter(Boolean::booleanValue).orElseThrow(
                () -> new CrateoException(CommonErrorCode.NOT_FOUND,
                        String.format(DETAIL_LOCATION_NOT_ACTIVE, locationId)));
    }

    /**
     * Locks {@code productIds}' product rows and their units, in ID order, so two counts of one product run one after
     * the other.
     *
     * @param productIds the products
     * @return the products, by ID
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when a product is missing
     */
    private Map<UUID, Product> lockProducts(Collection<UUID> productIds) {
        Map<UUID, Product> products = productRepo.findWithUnitsForUpdate(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        productIds.stream().filter(productId -> !products.containsKey(productId)).findFirst().ifPresent(productId -> {
            throw new CrateoException(CommonErrorCode.NOT_FOUND, String.format(DETAIL_PRODUCT_NOT_FOUND, productId));
        });
        return products;
    }

    /**
     * Checks that none of {@code productIds} has had a movement at {@code locationId}: opening stock is a product's
     * first movement there.
     *
     * @param locationId the location
     * @param productIds the products
     * @throws CrateoException with {@code COMMON_CONFLICT} when one has a balance there, which exists from its first
     *                         movement on
     */
    private void requireNoStockHistory(UUID locationId, Collection<UUID> productIds) {
        stockBalanceRepo.findProductIdsAt(locationId, productIds).stream().findFirst().ifPresent(productId -> {
            throw new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_STOCK_HISTORY_EXISTS, productId,
                    locationId));
        });
    }

    /**
     * Returns {@code product}'s unit {@code unitId}, if it is active.
     *
     * @param product the product
     * @param unitId  the unit
     * @return the unit
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when the product has no such active unit
     */
    private static ProductUnit requireUnit(Product product, UUID unitId) {
        return product.findUnit(unitId).filter(ProductUnit::isActive).orElseThrow(() -> new CrateoException(
                CommonErrorCode.NOT_FOUND, String.format(DETAIL_UNIT_NOT_ACTIVE, product.getId(), unitId)));
    }

    /**
     * Converts {@code qty} of {@code unit} to base units.
     *
     * @param product the product, for the message
     * @param unit    the unit
     * @param qty     the signed quantity; never zero
     * @return the signed quantity in base units
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when the result is beyond {@code MAX_BASE_QTY}
     */
    private static long baseQtyOf(Product product, ProductUnit unit, long qty) {
        if (unit.getBaseQty() > MAX_BASE_QTY / Math.abs(qty)) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED, String.format(DETAIL_QTY_TOO_LARGE,
                    product.getId()));
        }
        return qty * unit.getBaseQty();
    }
}
