package com.crateo.inventory.core.service.impl.transfer;

import static com.crateo.inventory.core.InventoryTestFixtures.CLOCK;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_QTY;
import static com.crateo.inventory.core.InventoryTestFixtures.product;
import static com.crateo.inventory.core.TransferTestFixtures.SENT_BASE;
import static com.crateo.inventory.core.TransferTestFixtures.SENT_PACKS;
import static com.crateo.inventory.core.TransferTestFixtures.newLine;
import static com.crateo.inventory.core.TransferTestFixtures.transfer;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PRODUCT_NOT_FOUND;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_LOCATION_NOT_ACTIVE;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_QTY_TOO_LARGE;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_UNIT_NOT_ACTIVE;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.DETAIL_NOT_ON_TRANSFER;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.DETAIL_OVER_RECEIVED;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.DETAIL_TRANSFER_NOT_FOUND;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.DETAIL_TRANSFER_NOT_SENT;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.OPERATION_RECEIVE_TRANSFER;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.OPERATION_SEND_TRANSFER;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.REASON_TRANSIT_LOSS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.inventory.api.event.TransferReceived;
import com.crateo.inventory.api.event.TransferSent;
import com.crateo.inventory.core.component.StockLedger;
import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.entity.ProductUnit;
import com.crateo.inventory.core.entity.StockTransfer;
import com.crateo.inventory.core.enums.MovementType;
import com.crateo.inventory.core.enums.SourceType;
import com.crateo.inventory.core.enums.TransferStatus;
import com.crateo.inventory.core.model.product.NewUnit;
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
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.outbox.OutboxWriter;
import com.crateo.platform.core.tenant.TenantContext;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.stubbing.OngoingStubbing;

/**
 * Unit tests for {@code StockTransferServiceImpl} with mocked repositories, ledger, idempotency and outbox: what a
 * send and a receipt check, post, save and publish, how a short line becomes a transit-loss write-off, and every
 * {@code NOT_FOUND}, {@code CONFLICT} and validation failure.
 */
class StockTransferServiceImplTest {

    private static final int WORK_ARGUMENT = 4;
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID FROM_ID = Ids.newId();
    private static final UUID TO_ID = Ids.newId();
    private static final UUID USER_ID = Ids.newId();
    private static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());
    private static final long PACKS_SENT = 3L;
    private static final long PACKS_ARRIVED = 2L;
    private static final long ABSURD_PACK_QTY = 2_000L;
    private static final String PALLET = "Pallet";

    private final LocationRepo locationRepo = mock(LocationRepo.class);
    private final ProductRepo productRepo = mock(ProductRepo.class);
    private final StockTransferRepo stockTransferRepo = mock(StockTransferRepo.class);
    private final StockLedger stockLedger = mock(StockLedger.class);
    private final CommandIdempotency commandIdempotency = mock(CommandIdempotency.class);
    private final OutboxWriter outboxWriter = mock(OutboxWriter.class);
    private final StockTransferServiceImpl stockTransferServiceImpl = new StockTransferServiceImpl(CLOCK,
            locationRepo, productRepo, stockTransferRepo, stockLedger, commandIdempotency, outboxWriter);

    private final Product product = product(BUSINESS_ID);
    private final ProductUnit packUnit = product.getUnits().get(1);

    /**
     * Verifies a send converts the quantity to base units, saves the transfer in transit with a line valued at the
     * product's average cost, posts one {@code TRANSFER_OUT} at the source linked to the transfer, writes the
     * {@code TransferSent} event and returns the transfer.
     */
    @Test
    void sendPostsTransferOutAndSavesTheTransfer() {
        SendTransferCommand command = sendCommand(PACKS_SENT);
        stubSend(command);

        StoredTransferDetail result = send(command);

        StockTransfer saved = savedTransfer();
        assertThat(saved.getFromLocationId()).isEqualTo(FROM_ID);
        assertThat(saved.getToLocationId()).isEqualTo(TO_ID);
        assertThat(saved.getStatus()).isEqualTo(TransferStatus.SENT);
        assertThat(saved.getSentAt()).isEqualTo(NOW);
        assertThat(saved.getLines()).singleElement().satisfies(line -> {
            assertThat(line.getProductId()).isEqualTo(product.getId());
            assertThat(line.getEnteredUnitId()).isEqualTo(packUnit.getId());
            assertThat(line.getEnteredQty()).isEqualTo(PACKS_SENT);
            assertThat(line.getQtyBaseSent()).isEqualTo(PACKS_SENT * PACK_QTY);
            assertThat(line.getUnitCost()).isEqualTo(product.getAvgCost());
        });
        PostingRequest request = postedRequests(1).getFirst();
        assertThat(request.locationId()).isEqualTo(FROM_ID);
        assertThat(request.userId()).isEqualTo(USER_ID);
        assertThat(request.idempotencyKey()).isEqualTo(KEY);
        assertThat(request.drafts()).singleElement().satisfies(draft -> {
            assertThat(draft.productId()).isEqualTo(product.getId());
            assertThat(draft.type()).isEqualTo(MovementType.TRANSFER_OUT);
            assertThat(draft.qtyBase()).isEqualTo(-PACKS_SENT * PACK_QTY);
            assertThat(draft.enteredUnitId()).isEqualTo(packUnit.getId());
            assertThat(draft.enteredQty()).isEqualTo(-PACKS_SENT);
            assertThat(draft.unitCost()).isEqualTo(product.getAvgCost());
            assertThat(draft.reason()).isNull();
            assertThat(draft.reversesId()).isNull();
            assertThat(draft.source()).isEqualTo(new MovementSource(SourceType.TRANSFER, saved.getId()));
        });
        verify(outboxWriter).write(new TransferSent(BUSINESS_ID, saved.getId(), FROM_ID, TO_ID, 1),
                saved.getVersion());
        assertThat(result).isEqualTo(StoredTransferDetail.from(saved));
    }

    /**
     * Verifies a repeat of a send returns the stored result and touches nothing.
     */
    @Test
    void sendRepeatReturnsTheStoredResult() {
        SendTransferCommand command = sendCommand(PACKS_SENT);
        StoredTransferDetail stored = StoredTransferDetail.from(transfer(BUSINESS_ID, FROM_ID, TO_ID,
                newLine(product.getId())));
        stubIdempotency(OPERATION_SEND_TRANSFER, command).thenReturn(stored);

        StoredTransferDetail result = send(command);

        assertThat(result).isSameAs(stored);
        verifyNoInteractions(locationRepo, productRepo, stockTransferRepo, stockLedger, outboxWriter);
    }

    /**
     * Verifies a send from or to a missing or inactive location fails with {@code NOT_FOUND} naming it, and nothing
     * is read, posted or saved.
     */
    @Test
    void sendRefusesAnInactiveLocation() {
        SendTransferCommand command = sendCommand(PACKS_SENT);
        runWork(OPERATION_SEND_TRANSFER, command);

        when(locationRepo.findActiveIds(Set.of(FROM_ID, TO_ID))).thenReturn(Set.of(TO_ID));
        Throwable source = catchThrowable(() -> send(command));
        when(locationRepo.findActiveIds(Set.of(FROM_ID, TO_ID))).thenReturn(Set.of(FROM_ID));
        Throwable destination = catchThrowable(() -> send(command));

        assertFailure(source, CommonErrorCode.NOT_FOUND, String.format(DETAIL_LOCATION_NOT_ACTIVE, FROM_ID));
        assertFailure(destination, CommonErrorCode.NOT_FOUND, String.format(DETAIL_LOCATION_NOT_ACTIVE, TO_ID));
        verifyNoInteractions(productRepo, stockTransferRepo, stockLedger, outboxWriter);
    }

    /**
     * Verifies a send of a missing product fails with {@code NOT_FOUND} naming it, and nothing is saved or posted.
     */
    @Test
    void sendRefusesAMissingProduct() {
        SendTransferCommand command = sendCommand(PACKS_SENT);
        runWork(OPERATION_SEND_TRANSFER, command);
        when(locationRepo.findActiveIds(Set.of(FROM_ID, TO_ID))).thenReturn(Set.of(FROM_ID, TO_ID));
        when(productRepo.findWithUnits(List.of(product.getId()))).thenReturn(List.of());

        Throwable thrown = catchThrowable(() -> send(command));

        assertFailure(thrown, CommonErrorCode.NOT_FOUND, String.format(DETAIL_PRODUCT_NOT_FOUND, product.getId()));
        verifyNoInteractions(stockTransferRepo, stockLedger, outboxWriter);
    }

    /**
     * Verifies a send in a unit the product lacks, or no longer uses, fails with {@code NOT_FOUND}.
     */
    @Test
    void sendRefusesAnInactiveUnit() {
        UUID stranger = Ids.newId();
        SendTransferCommand unknown = sendCommand(stranger, PACKS_SENT);
        stubSend(unknown);
        Throwable unknownUnit = catchThrowable(() -> send(unknown));

        packUnit.changeActive(false);
        SendTransferCommand deactivated = sendCommand(PACKS_SENT);
        stubSend(deactivated);
        Throwable inactiveUnit = catchThrowable(() -> send(deactivated));

        assertFailure(unknownUnit, CommonErrorCode.NOT_FOUND,
                String.format(DETAIL_UNIT_NOT_ACTIVE, product.getId(), stranger));
        assertFailure(inactiveUnit, CommonErrorCode.NOT_FOUND,
                String.format(DETAIL_UNIT_NOT_ACTIVE, product.getId(), packUnit.getId()));
        verifyNoInteractions(stockTransferRepo, stockLedger, outboxWriter);
    }

    /**
     * Verifies a send whose base quantity is beyond what a balance can hold fails with {@code VALIDATION_FAILED}.
     */
    @Test
    void sendRefusesAQuantityTooLarge() {
        UUID palletId = Ids.newId();
        product.addUnit(palletId, new NewUnit(PALLET, ABSURD_PACK_QTY, null));
        SendTransferCommand command = sendCommand(palletId, MAX_QTY);
        stubSend(command);

        Throwable thrown = catchThrowable(() -> send(command));

        assertFailure(thrown, CommonErrorCode.VALIDATION_FAILED,
                String.format(DETAIL_QTY_TOO_LARGE, product.getId()));
        verifyNoInteractions(stockTransferRepo, stockLedger, outboxWriter);
    }

    /**
     * Verifies a receipt with no short line brings everything in: one {@code TRANSFER_IN} for the full sent quantity
     * at the destination, linked to the transfer, no write-off, the transfer marked received by the user, and a
     * {@code TransferReceived} event with no loss.
     */
    @Test
    void receiveInFullPostsTransferIn() {
        StockTransfer transfer = sentTransfer();
        ReceiveTransferCommand command = receiveCommand(transfer);
        stubReceive(transfer, command);

        StoredTransferDetail result = receive(command);

        assertThat(transfer.getStatus()).isEqualTo(TransferStatus.RECEIVED);
        assertThat(transfer.getReceivedBy()).isEqualTo(USER_ID);
        assertThat(transfer.getReceivedAt()).isEqualTo(NOW);
        assertThat(transfer.getLines().getFirst().getQtyBaseReceived()).isEqualTo(SENT_BASE);
        PostingRequest request = postedRequests(1).getFirst();
        assertThat(request.locationId()).isEqualTo(TO_ID);
        assertThat(request.userId()).isEqualTo(USER_ID);
        assertThat(request.idempotencyKey()).isEqualTo(KEY);
        assertThat(request.drafts()).singleElement().satisfies(draft -> {
            assertThat(draft.type()).isEqualTo(MovementType.TRANSFER_IN);
            assertThat(draft.qtyBase()).isEqualTo(SENT_BASE);
            assertThat(draft.enteredQty()).isEqualTo(SENT_PACKS);
            assertThat(draft.reason()).isNull();
            assertThat(draft.source()).isEqualTo(new MovementSource(SourceType.TRANSFER, transfer.getId()));
        });
        verify(outboxWriter).write(new TransferReceived(BUSINESS_ID, transfer.getId(), FROM_ID, TO_ID, 0),
                transfer.getVersion());
        assertThat(result).isEqualTo(StoredTransferDetail.from(transfer));
    }

    /**
     * Verifies a short line is brought in in full and the part that did not arrive is written off afterwards at the
     * destination as a {@code WRITE_OFF} with the reason "Transit loss", linked to the transfer; the event counts
     * the line with loss.
     */
    @Test
    void receiveShortWritesOffTheTransitLoss() {
        StockTransfer transfer = sentTransfer();
        ReceiveTransferCommand command = receiveCommand(transfer, new ReceivedLine(product.getId(), PACKS_ARRIVED));
        stubReceive(transfer, command);

        receive(command);

        List<PostingRequest> requests = postedRequests(2);
        assertThat(requests.getFirst().drafts()).singleElement().satisfies(draft -> {
            assertThat(draft.type()).isEqualTo(MovementType.TRANSFER_IN);
            assertThat(draft.qtyBase()).isEqualTo(SENT_BASE);
        });
        PostingRequest lossRequest = requests.get(1);
        assertThat(lossRequest.locationId()).isEqualTo(TO_ID);
        assertThat(lossRequest.idempotencyKey()).isEqualTo(KEY);
        assertThat(lossRequest.drafts()).singleElement().satisfies(draft -> {
            assertThat(draft.productId()).isEqualTo(product.getId());
            assertThat(draft.type()).isEqualTo(MovementType.WRITE_OFF);
            assertThat(draft.qtyBase()).isEqualTo(-(SENT_PACKS - PACKS_ARRIVED) * PACK_QTY);
            assertThat(draft.enteredUnitId()).isEqualTo(transfer.getLines().getFirst().getEnteredUnitId());
            assertThat(draft.enteredQty()).isEqualTo(-(SENT_PACKS - PACKS_ARRIVED));
            assertThat(draft.unitCost()).isEqualTo(transfer.getLines().getFirst().getUnitCost());
            assertThat(draft.reason()).isEqualTo(REASON_TRANSIT_LOSS);
            assertThat(draft.source()).isEqualTo(new MovementSource(SourceType.TRANSFER, transfer.getId()));
        });
        assertThat(transfer.getLines().getFirst().getQtyBaseReceived()).isEqualTo(PACKS_ARRIVED * PACK_QTY);
        verify(outboxWriter).write(new TransferReceived(BUSINESS_ID, transfer.getId(), FROM_ID, TO_ID, 1),
                transfer.getVersion());
    }

    /**
     * Verifies nothing arriving writes the whole sent quantity off.
     */
    @Test
    void receiveNothingWritesOffEverything() {
        StockTransfer transfer = sentTransfer();
        ReceiveTransferCommand command = receiveCommand(transfer, new ReceivedLine(product.getId(), 0L));
        stubReceive(transfer, command);

        receive(command);

        MovementDraft loss = postedRequests(2).get(1).drafts().getFirst();
        assertThat(loss.qtyBase()).isEqualTo(-SENT_BASE);
        assertThat(loss.enteredQty()).isEqualTo(-SENT_PACKS);
        assertThat(transfer.getLines().getFirst().getQtyBaseReceived()).isZero();
    }

    /**
     * Verifies a short line that received all that was sent posts no write-off.
     */
    @Test
    void receiveWithAFullShortLineWritesNothingOff() {
        StockTransfer transfer = sentTransfer();
        ReceiveTransferCommand command = receiveCommand(transfer, new ReceivedLine(product.getId(), SENT_PACKS));
        stubReceive(transfer, command);

        receive(command);

        postedRequests(1);
        verify(outboxWriter).write(new TransferReceived(BUSINESS_ID, transfer.getId(), FROM_ID, TO_ID, 0),
                transfer.getVersion());
    }

    /**
     * Verifies a repeat of a receipt returns the stored result and touches nothing.
     */
    @Test
    void receiveRepeatReturnsTheStoredResult() {
        StockTransfer transfer = sentTransfer();
        ReceiveTransferCommand command = receiveCommand(transfer);
        StoredTransferDetail stored = StoredTransferDetail.from(transfer);
        stubIdempotency(OPERATION_RECEIVE_TRANSFER, command).thenReturn(stored);

        StoredTransferDetail result = receive(command);

        assertThat(result).isSameAs(stored);
        verifyNoInteractions(locationRepo, productRepo, stockTransferRepo, stockLedger, outboxWriter);
    }

    /**
     * Verifies a receipt at an inactive location fails with {@code NOT_FOUND} before the transfer is locked.
     */
    @Test
    void receiveChecksTheLocationBeforeLockingTheTransfer() {
        StockTransfer transfer = sentTransfer();
        ReceiveTransferCommand command = receiveCommand(transfer);
        runWork(OPERATION_RECEIVE_TRANSFER, command);
        when(locationRepo.findActiveIds(Set.of(TO_ID))).thenReturn(Set.of());

        Throwable thrown = catchThrowable(() -> receive(command));

        assertFailure(thrown, CommonErrorCode.NOT_FOUND, String.format(DETAIL_LOCATION_NOT_ACTIVE, TO_ID));
        verify(stockTransferRepo, never()).findWithLinesForUpdate(any());
        verifyNoInteractions(stockLedger, outboxWriter);
    }

    /**
     * Verifies a receipt of a missing transfer, or at a location that is not its destination, fails with
     * {@code NOT_FOUND} and posts nothing.
     */
    @Test
    void receiveRefusesAnotherLocationOrAMissingTransfer() {
        StockTransfer transfer = transfer(BUSINESS_ID, FROM_ID, Ids.newId(), newLine(product.getId()));
        ReceiveTransferCommand command = receiveCommand(transfer.getId());
        runWork(OPERATION_RECEIVE_TRANSFER, command);
        when(locationRepo.findActiveIds(Set.of(TO_ID))).thenReturn(Set.of(TO_ID));
        when(stockTransferRepo.findWithLinesForUpdate(transfer.getId())).thenReturn(Optional.of(transfer));
        Throwable elsewhere = catchThrowable(() -> receive(command));

        when(stockTransferRepo.findWithLinesForUpdate(transfer.getId())).thenReturn(Optional.empty());
        Throwable missing = catchThrowable(() -> receive(command));

        String detail = String.format(DETAIL_TRANSFER_NOT_FOUND, transfer.getId(), TO_ID);
        assertFailure(elsewhere, CommonErrorCode.NOT_FOUND, detail);
        assertFailure(missing, CommonErrorCode.NOT_FOUND, detail);
        verifyNoInteractions(stockLedger, outboxWriter);
    }

    /**
     * Verifies a transfer received already fails with {@code CONFLICT} naming its status, and posts nothing.
     */
    @Test
    void receiveRefusesATransferReceivedAlready() {
        StockTransfer transfer = sentTransfer();
        transfer.markReceived(USER_ID, NOW, Map.of());
        ReceiveTransferCommand command = receiveCommand(transfer);
        stubReceive(transfer, command);

        Throwable thrown = catchThrowable(() -> receive(command));

        assertFailure(thrown, CommonErrorCode.CONFLICT,
                String.format(DETAIL_TRANSFER_NOT_SENT, transfer.getId(), TransferStatus.RECEIVED));
        verifyNoInteractions(stockLedger, outboxWriter);
    }

    /**
     * Verifies a short line for a product the transfer does not carry fails with {@code VALIDATION_FAILED}.
     */
    @Test
    void receiveRefusesAProductNotOnTheTransfer() {
        StockTransfer transfer = sentTransfer();
        UUID stranger = Ids.newId();
        ReceiveTransferCommand command = receiveCommand(transfer, new ReceivedLine(stranger, 1L));
        stubReceive(transfer, command);

        Throwable thrown = catchThrowable(() -> receive(command));

        assertFailure(thrown, CommonErrorCode.VALIDATION_FAILED,
                String.format(DETAIL_NOT_ON_TRANSFER, stranger, transfer.getId()));
        verifyNoInteractions(stockLedger, outboxWriter);
    }

    /**
     * Verifies a short line with more than was sent fails with {@code VALIDATION_FAILED}, and posts nothing.
     */
    @Test
    void receiveRefusesMoreThanWasSent() {
        StockTransfer transfer = sentTransfer();
        ReceiveTransferCommand command = receiveCommand(transfer, new ReceivedLine(product.getId(), SENT_PACKS + 1));
        stubReceive(transfer, command);

        Throwable thrown = catchThrowable(() -> receive(command));

        assertFailure(thrown, CommonErrorCode.VALIDATION_FAILED,
                String.format(DETAIL_OVER_RECEIVED, SENT_PACKS + 1, product.getId(), SENT_PACKS));
        assertThat(transfer.getStatus()).isEqualTo(TransferStatus.SENT);
        verifyNoInteractions(stockLedger, outboxWriter);
    }

    /**
     * Builds a send of {@code packs} packs of the product, in its pack unit.
     *
     * @param packs how many packs
     * @return the command
     */
    private SendTransferCommand sendCommand(long packs) {
        return sendCommand(packUnit.getId(), packs);
    }

    /**
     * Builds a send of {@code qty} of {@code unitId} of the product from the source to the destination.
     *
     * @param unitId the unit
     * @param qty    how many of that unit
     * @return the command
     */
    private SendTransferCommand sendCommand(UUID unitId, long qty) {
        return new SendTransferCommand(FROM_ID, TO_ID, USER_ID, KEY, null,
                List.of(new TransferLineCommand(product.getId(), unitId, qty)));
    }

    /**
     * Builds a transfer in transit to the destination, with one line of {@code SENT_PACKS} packs of the product.
     *
     * @return the transfer
     */
    private StockTransfer sentTransfer() {
        NewTransferLine line = new NewTransferLine(product.getId(), packUnit.getId(), SENT_PACKS, SENT_BASE,
                product.getAvgCost());
        return transfer(BUSINESS_ID, FROM_ID, TO_ID, line);
    }

    /**
     * Builds a receipt of {@code transfer} at the destination by the user, with {@code shortLines}.
     *
     * @param transfer   the transfer
     * @param shortLines the products that arrived short
     * @return the command
     */
    private static ReceiveTransferCommand receiveCommand(StockTransfer transfer, ReceivedLine... shortLines) {
        return new ReceiveTransferCommand(TO_ID, transfer.getId(), USER_ID, KEY, List.of(shortLines));
    }

    /**
     * Builds a receipt of transfer {@code transferId} at the destination by the user, with no short line.
     *
     * @param transferId the transfer
     * @return the command
     */
    private static ReceiveTransferCommand receiveCommand(UUID transferId) {
        return new ReceiveTransferCommand(TO_ID, transferId, USER_ID, KEY, List.of());
    }

    /**
     * Makes the idempotent send run its work, with both locations active and the product readable.
     *
     * @param command the command
     */
    private void stubSend(SendTransferCommand command) {
        runWork(OPERATION_SEND_TRANSFER, command);
        when(locationRepo.findActiveIds(Set.of(FROM_ID, TO_ID))).thenReturn(Set.of(FROM_ID, TO_ID));
        when(productRepo.findWithUnits(List.of(product.getId()))).thenReturn(List.of(product));
    }

    /**
     * Makes the idempotent receipt run its work, with the destination active and {@code transfer} lockable.
     *
     * @param transfer the transfer in transit
     * @param command  the command
     */
    private void stubReceive(StockTransfer transfer, ReceiveTransferCommand command) {
        runWork(OPERATION_RECEIVE_TRANSFER, command);
        when(locationRepo.findActiveIds(Set.of(TO_ID))).thenReturn(Set.of(TO_ID));
        when(stockTransferRepo.findWithLinesForUpdate(transfer.getId())).thenReturn(Optional.of(transfer));
    }

    /**
     * Sends {@code command} in the business's tenant scope.
     *
     * @param command the command
     * @return the result
     */
    private StoredTransferDetail send(SendTransferCommand command) {
        return TenantContext.callAs(TenantId.of(BUSINESS_ID), () -> stockTransferServiceImpl.send(command));
    }

    /**
     * Receives {@code command} in the business's tenant scope.
     *
     * @param command the command
     * @return the result
     */
    private StoredTransferDetail receive(ReceiveTransferCommand command) {
        return TenantContext.callAs(TenantId.of(BUSINESS_ID), () -> stockTransferServiceImpl.receive(command));
    }

    /**
     * Returns the transfer the service saved.
     *
     * @return the transfer
     */
    private StockTransfer savedTransfer() {
        ArgumentCaptor<StockTransfer> saved = ArgumentCaptor.captor();
        verify(stockTransferRepo).save(saved.capture());
        return saved.getValue();
    }

    /**
     * Returns the posting requests the service handed to the ledger, checking how many there were.
     *
     * @param count how many were expected
     * @return the requests, in order
     */
    private List<PostingRequest> postedRequests(int count) {
        ArgumentCaptor<PostingRequest> posted = ArgumentCaptor.captor();
        verify(stockLedger, times(count)).post(posted.capture());
        return posted.getAllValues();
    }

    /**
     * Makes the idempotent call for {@code operation} run its work.
     *
     * @param operation the idempotent operation
     * @param command   the command
     */
    private void runWork(String operation, Object command) {
        stubIdempotency(operation, command)
                .thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(WORK_ARGUMENT).get());
    }

    /**
     * Starts a stub of the idempotent call for {@code operation} and {@code command}.
     *
     * @param operation the idempotent operation
     * @param command   the command
     * @return the stubbing to complete
     */
    private OngoingStubbing<StoredTransferDetail> stubIdempotency(String operation, Object command) {
        return when(commandIdempotency.call(eq(operation), eq(KEY), eq(command), eq(StoredTransferDetail.class),
                any()));
    }

    /**
     * Asserts {@code thrown} is a {@code CrateoException} with {@code code} and {@code detail}.
     *
     * @param thrown what the call threw
     * @param code   the expected error code
     * @param detail the expected detail
     */
    private static void assertFailure(Throwable thrown, CommonErrorCode code, String detail) {
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(code);
    }
}
