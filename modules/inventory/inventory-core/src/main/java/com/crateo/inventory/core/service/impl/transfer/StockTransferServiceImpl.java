package com.crateo.inventory.core.service.impl.transfer;

import static com.crateo.inventory.core.constant.InventoryConstants.INVENTORY_COMMAND_IDEMPOTENCY;
import static com.crateo.inventory.core.constant.InventoryConstants.INVENTORY_OUTBOX_WRITER;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PRODUCT_NOT_FOUND;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_LOCATION_NOT_ACTIVE;
import static com.crateo.inventory.core.constant.stock.StockConstants.NO_STOCK;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.DETAIL_NOT_ON_TRANSFER;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.DETAIL_OVER_RECEIVED;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.DETAIL_TRANSFER_NOT_FOUND;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.DETAIL_TRANSFER_NOT_SENT;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.OPERATION_RECEIVE_TRANSFER;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.OPERATION_SEND_TRANSFER;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.REASON_TRANSIT_LOSS;
import static com.crateo.inventory.core.util.StockQuantities.baseQtyOf;
import static com.crateo.inventory.core.util.StockQuantities.requireUnit;

import com.crateo.inventory.api.event.TransferReceived;
import com.crateo.inventory.api.event.TransferSent;
import com.crateo.inventory.core.component.StockLedger;
import com.crateo.inventory.core.config.InventoryTransactional;
import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.entity.ProductUnit;
import com.crateo.inventory.core.entity.StockTransfer;
import com.crateo.inventory.core.entity.StockTransferLine;
import com.crateo.inventory.core.enums.MovementType;
import com.crateo.inventory.core.enums.SourceType;
import com.crateo.inventory.core.enums.TransferStatus;
import com.crateo.inventory.core.model.stock.MovementDraft;
import com.crateo.inventory.core.model.stock.MovementSource;
import com.crateo.inventory.core.model.stock.PostingRequest;
import com.crateo.inventory.core.model.transfer.NewTransferLine;
import com.crateo.inventory.core.model.transfer.ReceiveTransferCommand;
import com.crateo.inventory.core.model.transfer.ReceivedLine;
import com.crateo.inventory.core.model.transfer.SendTransferCommand;
import com.crateo.inventory.core.model.transfer.StoredTransferDetail;
import com.crateo.inventory.core.model.transfer.TransferLineCommand;
import com.crateo.inventory.core.repo.LocationRepo;
import com.crateo.inventory.core.repo.ProductRepo;
import com.crateo.inventory.core.repo.StockTransferRepo;
import com.crateo.inventory.core.service.transfer.StockTransferService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.outbox.OutboxWriter;
import com.crateo.platform.core.tenant.TenantContext;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.commons.collections4.CollectionUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * The {@code StockTransferService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class StockTransferServiceImpl implements StockTransferService {

    private static final Logger log = LoggerFactory.getLogger(StockTransferServiceImpl.class);

    private final Clock clock;
    private final LocationRepo locationRepo;
    private final ProductRepo productRepo;
    private final StockTransferRepo stockTransferRepo;
    private final StockLedger stockLedger;
    private final CommandIdempotency commandIdempotency;
    private final OutboxWriter outboxWriter;

    /**
     * Creates the service.
     *
     * @param clock              the clock that stamps each transfer step
     * @param locationRepo       the location rows
     * @param productRepo        the product rows
     * @param stockTransferRepo  the transfer rows
     * @param stockLedger        posts the movements
     * @param commandIdempotency the inventory module's command idempotency
     * @param outboxWriter       the inventory module's outbox
     */
    public StockTransferServiceImpl(
            Clock clock,
            LocationRepo locationRepo,
            ProductRepo productRepo,
            StockTransferRepo stockTransferRepo,
            StockLedger stockLedger,
            @Qualifier(INVENTORY_COMMAND_IDEMPOTENCY) CommandIdempotency commandIdempotency,
            @Qualifier(INVENTORY_OUTBOX_WRITER) OutboxWriter outboxWriter
    ) {
        this.clock = clock;
        this.locationRepo = locationRepo;
        this.productRepo = productRepo;
        this.stockTransferRepo = stockTransferRepo;
        this.stockLedger = stockLedger;
        this.commandIdempotency = commandIdempotency;
        this.outboxWriter = outboxWriter;
    }

    @Override
    @InventoryTransactional
    public StoredTransferDetail send(SendTransferCommand command) {
        return commandIdempotency.call(OPERATION_SEND_TRANSFER, command.idempotencyKey(), command,
                StoredTransferDetail.class, () -> sendOnce(command));
    }

    @Override
    @InventoryTransactional
    public StoredTransferDetail receive(ReceiveTransferCommand command) {
        return commandIdempotency.call(OPERATION_RECEIVE_TRANSFER, command.idempotencyKey(), command,
                StoredTransferDetail.class, () -> receiveOnce(command));
    }

    /**
     * Sends {@code command}'s transfer: checks the locations and products, saves the transfer with its lines, posts
     * the {@code TRANSFER_OUT} movements and writes the {@code TransferSent} event.
     *
     * @param command the request
     * @return the transfer with its lines
     */
    private StoredTransferDetail sendOnce(SendTransferCommand command) {
        requireActiveLocations(command.fromLocationId(), command.toLocationId());
        Map<UUID, Product> products = loadProducts(command.lines());
        StockTransfer transfer = new StockTransfer(Ids.newId(), TenantContext.current().value(), command,
                clock.instant());
        List<NewTransferLine> lines = command.lines().stream()
                .map(line -> newLine(line, products.get(line.productId())))
                .toList();
        lines.forEach(line -> transfer.addLine(Ids.newId(), line));
        stockTransferRepo.save(transfer);
        List<MovementDraft> drafts = lines.stream().map(line -> outgoingDraft(transfer.getId(), line)).toList();
        stockLedger.post(new PostingRequest(command.fromLocationId(), command.userId(), command.idempotencyKey(),
                drafts));
        outboxWriter.write(new TransferSent(transfer.getBusinessId(), transfer.getId(), transfer.getFromLocationId(),
                transfer.getToLocationId(), lines.size()), transfer.getVersion());
        log.info("Sent transfer {} from location {} to {} with {} lines", transfer.getId(),
                transfer.getFromLocationId(), transfer.getToLocationId(), lines.size());
        return StoredTransferDetail.from(transfer);
    }

    /**
     * Receives {@code command}'s transfer: checks the location, locks the transfer, marks it received, posts the
     * {@code TRANSFER_IN} movements and any transit-loss write-offs, and writes the {@code TransferReceived} event.
     *
     * @param command the request
     * @return the transfer with its lines, as received
     */
    private StoredTransferDetail receiveOnce(ReceiveTransferCommand command) {
        requireActiveLocations(command.locationId());
        StockTransfer transfer = lockInTransit(command);
        Map<UUID, Long> receivedBase = receivedBaseByProduct(transfer, command.shortLines());
        transfer.markReceived(command.userId(), clock.instant(), receivedBase);
        postIncoming(transfer, command);
        int linesWithLoss = postTransitLoss(transfer, command);
        outboxWriter.write(new TransferReceived(transfer.getBusinessId(), transfer.getId(),
                transfer.getFromLocationId(), transfer.getToLocationId(), linesWithLoss), transfer.getVersion());
        log.info("Received transfer {} at location {} with {} lines short", transfer.getId(), command.locationId(),
                linesWithLoss);
        return StoredTransferDetail.from(transfer);
    }

    /**
     * Checks that every one of {@code locationIds} is an active location of the current tenant, in one query.
     *
     * @param locationIds the locations
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when one is missing or inactive
     */
    private void requireActiveLocations(UUID... locationIds) {
        Set<UUID> active = locationRepo.findActiveIds(Set.of(locationIds));
        Stream.of(locationIds).filter(locationId -> !active.contains(locationId)).findFirst().ifPresent(locationId -> {
            throw new CrateoException(CommonErrorCode.NOT_FOUND, String.format(DETAIL_LOCATION_NOT_ACTIVE,
                    locationId));
        });
    }

    /**
     * Reads the products of {@code lines} with their units, in one query.
     *
     * @param lines the lines
     * @return the products, by ID
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when a product is missing
     */
    private Map<UUID, Product> loadProducts(List<TransferLineCommand> lines) {
        List<UUID> productIds = lines.stream().map(TransferLineCommand::productId).toList();
        Map<UUID, Product> products = productRepo.findWithUnits(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        productIds.stream().filter(productId -> !products.containsKey(productId)).findFirst().ifPresent(productId -> {
            throw new CrateoException(CommonErrorCode.NOT_FOUND, String.format(DETAIL_PRODUCT_NOT_FOUND, productId));
        });
        return products;
    }

    /**
     * Converts {@code line} to base units and values it at {@code product}'s average cost.
     *
     * @param line    the line asked for
     * @param product the product, with its units
     * @return the line to store
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when the unit is not an active unit of the product, or
     *                         {@code COMMON_VALIDATION_FAILED} when the quantity is too large
     */
    private static NewTransferLine newLine(TransferLineCommand line, Product product) {
        ProductUnit unit = requireUnit(product, line.unitId());
        return new NewTransferLine(product.getId(), unit.getId(), line.qty(), baseQtyOf(product, unit, line.qty()),
                product.getAvgCost());
    }

    /**
     * Builds the movement that takes {@code line} out of the source.
     *
     * @param transferId the transfer, the movement's source
     * @param line       the line
     * @return the {@code TRANSFER_OUT} movement
     */
    private static MovementDraft outgoingDraft(UUID transferId, NewTransferLine line) {
        return new MovementDraft(line.productId(), MovementType.TRANSFER_OUT, -line.qtyBase(), line.unitId(),
                -line.enteredQty(), line.unitCost(), null, null, transferSource(transferId));
    }

    /**
     * Locks the transfer {@code command.transferId()} and checks it is in transit to {@code command.locationId()}.
     *
     * @param command the request
     * @return the transfer with its lines, locked
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when the location is not its destination, or
     *                         {@code COMMON_CONFLICT} when it was received already
     */
    private StockTransfer lockInTransit(ReceiveTransferCommand command) {
        StockTransfer transfer = stockTransferRepo.findWithLinesForUpdate(command.transferId())
                .filter(found -> found.getToLocationId().equals(command.locationId()))
                .orElseThrow(() -> new CrateoException(CommonErrorCode.NOT_FOUND, String.format(
                        DETAIL_TRANSFER_NOT_FOUND, command.transferId(), command.locationId())));
        if (transfer.getStatus() != TransferStatus.SENT) {
            throw new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_TRANSFER_NOT_SENT,
                    transfer.getId(), transfer.getStatus()));
        }
        return transfer;
    }

    /**
     * Converts the short lines to base units. A product not listed arrives in full. O(n) with a map.
     *
     * @param transfer   the transfer
     * @param shortLines the products that arrived short, in the unit they were sent in
     * @return the base units that arrived, by product, for the listed products only
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a product is not on the transfer or more
     *                         arrived than was sent
     */
    private Map<UUID, Long> receivedBaseByProduct(StockTransfer transfer, List<ReceivedLine> shortLines) {
        Map<UUID, StockTransferLine> lines = transfer.getLines().stream()
                .collect(Collectors.toMap(StockTransferLine::getProductId, Function.identity()));
        Map<UUID, Long> receivedBase = new HashMap<>();
        for (ReceivedLine shortLine : shortLines) {
            StockTransferLine line = lines.get(shortLine.productId());
            if (Objects.isNull(line)) {
                throw new CrateoException(CommonErrorCode.VALIDATION_FAILED, String.format(DETAIL_NOT_ON_TRANSFER,
                        shortLine.productId(), transfer.getId()));
            }
            if (shortLine.qty() > line.getEnteredQty()) {
                throw new CrateoException(CommonErrorCode.VALIDATION_FAILED, String.format(DETAIL_OVER_RECEIVED,
                        shortLine.qty(), shortLine.productId(), line.getEnteredQty()));
            }
            receivedBase.put(shortLine.productId(), shortLine.qty() * baseQtyPerUnit(line));
        }
        return receivedBase;
    }

    /**
     * Posts a {@code TRANSFER_IN} for everything the transfer sent, at its destination. What did not arrive is
     * written off afterwards, since stock can only be written off where it is held.
     *
     * @param transfer the transfer, marked received
     * @param command  the request
     */
    private void postIncoming(StockTransfer transfer, ReceiveTransferCommand command) {
        List<MovementDraft> drafts = transfer.getLines().stream()
                .map(line -> new MovementDraft(line.getProductId(), MovementType.TRANSFER_IN, line.getQtyBaseSent(),
                        line.getEnteredUnitId(), line.getEnteredQty(), line.getUnitCost(), null, null,
                        transferSource(transfer.getId())))
                .toList();
        stockLedger.post(new PostingRequest(command.locationId(), command.userId(), command.idempotencyKey(), drafts));
    }

    /**
     * Writes off, at the destination, what did not arrive of each line, with the reason "Transit loss".
     *
     * @param transfer the transfer, marked received
     * @param command  the request
     * @return how many lines arrived short
     */
    private int postTransitLoss(StockTransfer transfer, ReceiveTransferCommand command) {
        List<MovementDraft> drafts = transfer.getLines().stream()
                .filter(line -> line.getQtyBaseLost() > NO_STOCK)
                .map(line -> transitLossDraft(transfer.getId(), line))
                .toList();
        if (CollectionUtils.isNotEmpty(drafts)) {
            stockLedger.post(new PostingRequest(command.locationId(), command.userId(), command.idempotencyKey(),
                    drafts));
        }
        return drafts.size();
    }

    /**
     * Builds the write-off of the part of {@code line} that did not arrive.
     *
     * @param transferId the transfer, the movement's source
     * @param line       the line, received short
     * @return the {@code WRITE_OFF} movement
     */
    private static MovementDraft transitLossDraft(UUID transferId, StockTransferLine line) {
        long lostBase = line.getQtyBaseLost();
        return new MovementDraft(line.getProductId(), MovementType.WRITE_OFF, -lostBase, line.getEnteredUnitId(),
                -(lostBase / baseQtyPerUnit(line)), line.getUnitCost(), REASON_TRANSIT_LOSS, null,
                transferSource(transferId));
    }

    /**
     * Returns how many base units one unit of {@code line} holds: what was sent in base units over what was sent in
     * its unit, which divides exactly.
     *
     * @param line the line
     * @return the base units per unit
     */
    private static long baseQtyPerUnit(StockTransferLine line) {
        return line.getQtyBaseSent() / line.getEnteredQty();
    }

    /**
     * Returns the source link of the movements of transfer {@code transferId}.
     *
     * @param transferId the transfer
     * @return the link
     */
    private static MovementSource transferSource(UUID transferId) {
        return new MovementSource(SourceType.TRANSFER, transferId);
    }
}
