package com.crateo.inventory.core.service.impl.stock;

import static com.crateo.inventory.core.InventoryTestFixtures.CLOCK;
import static com.crateo.inventory.core.InventoryTestFixtures.COST_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_QTY;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.InventoryTestFixtures.product;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.StockTestFixtures.REASON;
import static com.crateo.inventory.core.StockTestFixtures.UNIT_COST;
import static com.crateo.inventory.core.StockTestFixtures.draft;
import static com.crateo.inventory.core.StockTestFixtures.movement;
import static com.crateo.inventory.core.StockTestFixtures.postingRequest;
import static com.crateo.inventory.core.constant.product.ProductConstants.COST_SCALE;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PRODUCT_NOT_FOUND;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_LOCATION_NOT_ACTIVE;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_MOVEMENT_NOT_FOUND;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_NOT_REVERSIBLE;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_PRODUCT_REPEATED;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_QTY_TOO_LARGE;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_STOCK_HISTORY_EXISTS;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_UNIT_NOT_ACTIVE;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MIN_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.OPERATION_POST_ADJUSTMENT;
import static com.crateo.inventory.core.constant.stock.StockConstants.OPERATION_POST_OPENING;
import static com.crateo.inventory.core.constant.stock.StockConstants.OPERATION_POST_WRITE_OFF;
import static com.crateo.inventory.core.constant.stock.StockConstants.OPERATION_REVERSE_MOVEMENT;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.inventory.core.component.ProductLoader;
import com.crateo.inventory.core.component.StockLedger;
import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.entity.ProductUnit;
import com.crateo.inventory.core.entity.StockMovement;
import com.crateo.inventory.core.enums.MovementType;
import com.crateo.inventory.core.model.product.NewUnit;
import com.crateo.inventory.core.model.stock.MovementDraft;
import com.crateo.inventory.core.model.stock.OpeningCommand;
import com.crateo.inventory.core.model.stock.OpeningLine;
import com.crateo.inventory.core.model.stock.PostedMovements;
import com.crateo.inventory.core.model.stock.PostingRequest;
import com.crateo.inventory.core.model.stock.ProductOnHandView;
import com.crateo.inventory.core.model.stock.ReversalCommand;
import com.crateo.inventory.core.model.stock.StockChange;
import com.crateo.inventory.core.model.stock.StoredMovement;
import com.crateo.inventory.core.repo.LocationRepo;
import com.crateo.inventory.core.repo.ProductRepo;
import com.crateo.inventory.core.repo.StockBalanceRepo;
import com.crateo.inventory.core.repo.StockMovementRepo;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.stubbing.OngoingStubbing;

/**
 * Unit tests for {@code StockPostingServiceImpl} with mocked repositories, ledger and idempotency, and a real
 * {@code ProductLoader}: the checks and drafts of openings, adjustments, write-offs and reversals, the average cost,
 * and every {@code NOT_FOUND}, {@code CONFLICT} and validation failure.
 */
class StockPostingServiceImplTest {

    private static final int WORK_ARGUMENT = 4;
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID LOCATION_ID = Ids.newId();
    private static final UUID USER_ID = Ids.newId();
    private static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());
    private static final long OPENING_PACKS = 2L;
    private static final long PACK_COST = 720_000L;
    private static final long HELD_ELSEWHERE = 10L;
    private static final BigDecimal COST_PER_BASE_UNIT = new BigDecimal("30000.0000");
    private static final BigDecimal BLENDED_AVG_COST = new BigDecimal("29137.9310");
    private static final long WRITTEN_OFF = 3L;
    private static final long ABSURD_PACK_QTY = 2_000L;
    private static final String PALLET = "Pallet";

    private final LocationRepo locationRepo = mock(LocationRepo.class);
    private final ProductRepo productRepo = mock(ProductRepo.class);
    private final StockBalanceRepo stockBalanceRepo = mock(StockBalanceRepo.class);
    private final StockMovementRepo stockMovementRepo = mock(StockMovementRepo.class);
    private final StockLedger stockLedger = mock(StockLedger.class);
    private final CommandIdempotency commandIdempotency = mock(CommandIdempotency.class);
    private final StockPostingServiceImpl stockPostingServiceImpl = new StockPostingServiceImpl(CLOCK, locationRepo,
            productRepo, stockBalanceRepo, stockMovementRepo, new ProductLoader(productRepo), stockLedger,
            commandIdempotency);

    private final Product product = product(BUSINESS_ID);
    private final ProductUnit baseUnit = product.getUnits().get(0);
    private final ProductUnit packUnit = product.getUnits().get(1);

    /**
     * Verifies an opening in a pack unit converts the quantity to base units, values it at the cost per base unit,
     * moves the product's average to the weighted average with the stock held elsewhere, and posts one
     * {@code OPENING} draft under the opening operation and the command's key.
     */
    @Test
    void openingPostsTheDraftAndBlendsTheAverageCost() {
        OpeningCommand command = openingCommand(openingLine(packUnit, OPENING_PACKS, PACK_COST));
        stubOpening(command, HELD_ELSEWHERE);

        PostedMovements result = stockPostingServiceImpl.openStock(command);

        MovementDraft draft = postedRequest().drafts().getFirst();
        assertThat(draft.type()).isEqualTo(MovementType.OPENING);
        assertThat(draft.qtyBase()).isEqualTo(OPENING_PACKS * PACK_QTY);
        assertThat(draft.enteredUnitId()).isEqualTo(packUnit.getId());
        assertThat(draft.enteredQty()).isEqualTo(OPENING_PACKS);
        assertThat(draft.unitCost()).isEqualTo(COST_PER_BASE_UNIT);
        assertThat(draft.reason()).isNull();
        assertThat(draft.reversesId()).isNull();
        assertThat(product.getAvgCost()).isEqualTo(BLENDED_AVG_COST);
        assertThat(product.getUpdatedBy()).isEqualTo(USER_ID);
        assertThat(product.getUpdatedAt()).isEqualTo(NOW);
        assertThat(result.movements()).hasSize(1);
        assertThat(postedRequest().locationId()).isEqualTo(LOCATION_ID);
        assertThat(postedRequest().idempotencyKey()).isEqualTo(KEY);
    }

    /**
     * Verifies an opening of a product held nowhere else takes the line's cost as the new average.
     */
    @Test
    void openingTakesTheLineCostWhenNothingIsHeldElsewhere() {
        OpeningCommand command = openingCommand(openingLine(packUnit, OPENING_PACKS, PACK_COST));
        stubOpening(command, 0L);
        when(stockBalanceRepo.sumOnHand(List.of(product.getId()))).thenReturn(List.of());

        stockPostingServiceImpl.openStock(command);

        assertThat(product.getAvgCost()).isEqualTo(COST_PER_BASE_UNIT);
    }

    /**
     * Verifies a repeat of an opening returns the stored result and touches no repository.
     */
    @Test
    void openingRepeatReturnsTheStoredResult() {
        OpeningCommand command = openingCommand(openingLine(packUnit, OPENING_PACKS, PACK_COST));
        PostedMovements stored = new PostedMovements(List.of());
        stubIdempotency(OPERATION_POST_OPENING, command.idempotencyKey(), command).thenReturn(stored);

        PostedMovements result = stockPostingServiceImpl.openStock(command);

        assertThat(result).isSameAs(stored);
        verifyNoInteractions(locationRepo, productRepo, stockBalanceRepo, stockMovementRepo, stockLedger);
    }

    /**
     * Verifies a product on two lines is refused before any query, naming the product.
     */
    @Test
    void openingRefusesAProductOnTwoLines() {
        OpeningCommand command = openingCommand(openingLine(packUnit, 1L, PACK_COST),
                openingLine(baseUnit, 1L, COST_PRICE));
        runWork(OPERATION_POST_OPENING, command.idempotencyKey(), command);

        Throwable thrown = catchThrowable(() -> stockPostingServiceImpl.openStock(command));

        assertFailure(thrown, CommonErrorCode.VALIDATION_FAILED,
                String.format(DETAIL_PRODUCT_REPEATED, product.getId()));
        verifyNoInteractions(locationRepo, productRepo, stockBalanceRepo, stockMovementRepo, stockLedger);
    }

    /**
     * Verifies an opening at a missing or inactive location fails with {@code NOT_FOUND} and posts nothing.
     */
    @Test
    void openingRefusesAnInactiveLocation() {
        OpeningCommand command = openingCommand(openingLine(packUnit, 1L, PACK_COST));
        runWork(OPERATION_POST_OPENING, command.idempotencyKey(), command);
        when(locationRepo.findActiveStatus(LOCATION_ID)).thenReturn(Optional.of(false));

        Throwable thrown = catchThrowable(() -> stockPostingServiceImpl.openStock(command));

        assertFailure(thrown, CommonErrorCode.NOT_FOUND, String.format(DETAIL_LOCATION_NOT_ACTIVE, LOCATION_ID));
        verifyNoInteractions(productRepo, stockLedger);
    }

    /**
     * Verifies an opening of a product the business does not have fails with {@code NOT_FOUND}.
     */
    @Test
    void openingRefusesAMissingProduct() {
        OpeningCommand command = openingCommand(openingLine(packUnit, 1L, PACK_COST));
        runWork(OPERATION_POST_OPENING, command.idempotencyKey(), command);
        when(locationRepo.findActiveStatus(LOCATION_ID)).thenReturn(Optional.of(true));
        when(productRepo.findWithUnitsForUpdate(List.of(product.getId()))).thenReturn(List.of());

        Throwable thrown = catchThrowable(() -> stockPostingServiceImpl.openStock(command));

        assertFailure(thrown, CommonErrorCode.NOT_FOUND, String.format(DETAIL_PRODUCT_NOT_FOUND, product.getId()));
        verifyNoInteractions(stockLedger);
    }

    /**
     * Verifies an opening of a product that already has stock history at the location fails with {@code CONFLICT}.
     */
    @Test
    void openingRefusesAProductWithStockHistory() {
        OpeningCommand command = openingCommand(openingLine(packUnit, 1L, PACK_COST));
        runWork(OPERATION_POST_OPENING, command.idempotencyKey(), command);
        when(locationRepo.findActiveStatus(LOCATION_ID)).thenReturn(Optional.of(true));
        when(productRepo.findWithUnitsForUpdate(List.of(product.getId()))).thenReturn(List.of(product));
        when(stockBalanceRepo.findProductIdsAt(LOCATION_ID, List.of(product.getId())))
                .thenReturn(Set.of(product.getId()));

        Throwable thrown = catchThrowable(() -> stockPostingServiceImpl.openStock(command));

        assertFailure(thrown, CommonErrorCode.CONFLICT,
                String.format(DETAIL_STOCK_HISTORY_EXISTS, product.getId(), LOCATION_ID));
        verifyNoInteractions(stockLedger);
        assertThat(product.getAvgCost()).isEqualByComparingTo(BigDecimal.valueOf(COST_PRICE));
    }

    /**
     * Verifies an opening in a unit the product lacks, or one it deactivated, fails with {@code NOT_FOUND}.
     */
    @Test
    void openingRefusesAUnitThatIsNotActive() {
        UUID strangerUnitId = Ids.newId();
        OpeningCommand stranger = openingCommand(new OpeningLine(product.getId(), strangerUnitId, 1L, PACK_COST));
        stubOpening(stranger, 0L);

        Throwable unknown = catchThrowable(() -> stockPostingServiceImpl.openStock(stranger));

        assertFailure(unknown, CommonErrorCode.NOT_FOUND,
                String.format(DETAIL_UNIT_NOT_ACTIVE, product.getId(), strangerUnitId));

        packUnit.changeActive(false);
        OpeningCommand deactivated = openingCommand(openingLine(packUnit, 1L, PACK_COST));
        stubOpening(deactivated, 0L);

        Throwable inactive = catchThrowable(() -> stockPostingServiceImpl.openStock(deactivated));

        assertFailure(inactive, CommonErrorCode.NOT_FOUND,
                String.format(DETAIL_UNIT_NOT_ACTIVE, product.getId(), packUnit.getId()));
        verify(stockLedger, never()).post(any());
    }

    /**
     * Verifies an opening whose quantity in base units is beyond the limit fails with a validation error.
     */
    @Test
    void openingRefusesAQuantityTooLargeInBaseUnits() {
        UUID palletId = Ids.newId();
        product.addUnit(palletId, new NewUnit(PALLET, ABSURD_PACK_QTY, null));
        OpeningCommand command = openingCommand(new OpeningLine(product.getId(), palletId, MAX_QTY, PACK_COST));
        stubOpening(command, 0L);

        Throwable thrown = catchThrowable(() -> stockPostingServiceImpl.openStock(command));

        assertFailure(thrown, CommonErrorCode.VALIDATION_FAILED,
                String.format(DETAIL_QTY_TOO_LARGE, product.getId()));
    }

    /**
     * Verifies an adjustment in a pack unit posts a signed {@code ADJUSTMENT} draft in base units, valued at the
     * product's average cost, with the reason, and leaves the average alone.
     */
    @Test
    void adjustmentPostsASignedDraftAtTheAverageCost() {
        StockChange change = stockChange(packUnit, -OPENING_PACKS);
        stubChange(OPERATION_POST_ADJUSTMENT, change);

        PostedMovements result = stockPostingServiceImpl.adjust(change);

        MovementDraft draft = postedRequest().drafts().getFirst();
        assertThat(draft.type()).isEqualTo(MovementType.ADJUSTMENT);
        assertThat(draft.productId()).isEqualTo(product.getId());
        assertThat(draft.qtyBase()).isEqualTo(-OPENING_PACKS * PACK_QTY);
        assertThat(draft.enteredQty()).isEqualTo(-OPENING_PACKS);
        assertThat(draft.enteredUnitId()).isEqualTo(packUnit.getId());
        assertThat(draft.unitCost()).isEqualTo(product.getAvgCost());
        assertThat(draft.reason()).isEqualTo(REASON);
        assertThat(result.movements()).hasSize(1);
        assertThat(product.getAvgCost()).isEqualTo(BigDecimal.valueOf(COST_PRICE).setScale(COST_SCALE));
    }

    /**
     * Verifies an adjustment at an inactive location, of a missing product or in an inactive unit fails with
     * {@code NOT_FOUND}.
     */
    @Test
    void adjustmentRefusesWhatDoesNotExist() {
        StockChange change = stockChange(baseUnit, QTY);
        runWork(OPERATION_POST_ADJUSTMENT, change.idempotencyKey(), change);
        when(locationRepo.findActiveStatus(LOCATION_ID)).thenReturn(Optional.empty());

        Throwable location = catchThrowable(() -> stockPostingServiceImpl.adjust(change));

        assertFailure(location, CommonErrorCode.NOT_FOUND, String.format(DETAIL_LOCATION_NOT_ACTIVE, LOCATION_ID));

        when(locationRepo.findActiveStatus(LOCATION_ID)).thenReturn(Optional.of(true));
        when(productRepo.findWithUnitsById(product.getId())).thenReturn(Optional.empty());

        Throwable missing = catchThrowable(() -> stockPostingServiceImpl.adjust(change));

        assertFailure(missing, CommonErrorCode.NOT_FOUND, String.format(DETAIL_PRODUCT_NOT_FOUND, product.getId()));

        when(productRepo.findWithUnitsById(product.getId())).thenReturn(Optional.of(product));
        baseUnit.changeActive(false);

        Throwable inactive = catchThrowable(() -> stockPostingServiceImpl.adjust(change));

        assertFailure(inactive, CommonErrorCode.NOT_FOUND,
                String.format(DETAIL_UNIT_NOT_ACTIVE, product.getId(), baseUnit.getId()));
        verifyNoInteractions(stockLedger);
    }

    /**
     * Verifies a write-off posts a negative {@code WRITE_OFF} draft of the quantity given.
     */
    @Test
    void writeOffPostsANegativeDraft() {
        StockChange change = stockChange(baseUnit, WRITTEN_OFF);
        stubChange(OPERATION_POST_WRITE_OFF, change);

        stockPostingServiceImpl.writeOff(change);

        MovementDraft draft = postedRequest().drafts().getFirst();
        assertThat(draft.type()).isEqualTo(MovementType.WRITE_OFF);
        assertThat(draft.qtyBase()).isEqualTo(-WRITTEN_OFF);
        assertThat(draft.enteredQty()).isEqualTo(-WRITTEN_OFF);
    }

    /**
     * Verifies a write-off of a negative quantity is refused before anything runs.
     */
    @Test
    void writeOffRefusesANegativeQuantity() {
        StockChange change = stockChange(baseUnit, -WRITTEN_OFF);

        assertValidationFailure(() -> stockPostingServiceImpl.writeOff(change),
                String.format(MSG_AT_LEAST, FIELD_QTY, MIN_QTY, -WRITTEN_OFF));
        verifyNoInteractions(commandIdempotency, stockLedger);
    }

    /**
     * Verifies a reversal posts the original's opposite, in the same unit and at the same cost, pointing back at it.
     */
    @Test
    void reversalPostsTheOppositeOfTheOriginal() {
        StockMovement original = original(draft(product.getId(), -WRITTEN_OFF));
        ReversalCommand command = reversalCommand(original.getId(), REASON);
        stubReversal(command, original);

        PostedMovements result = stockPostingServiceImpl.reverse(command);

        MovementDraft draft = postedRequest().drafts().getFirst();
        assertThat(draft.type()).isEqualTo(MovementType.REVERSAL);
        assertThat(draft.productId()).isEqualTo(product.getId());
        assertThat(draft.qtyBase()).isEqualTo(WRITTEN_OFF);
        assertThat(draft.enteredQty()).isEqualTo(WRITTEN_OFF);
        assertThat(draft.enteredUnitId()).isEqualTo(original.getEnteredUnitId());
        assertThat(draft.unitCost()).isEqualTo(UNIT_COST);
        assertThat(draft.reason()).isEqualTo(REASON);
        assertThat(draft.reversesId()).isEqualTo(original.getId());
        assertThat(result.movements()).hasSize(1);
    }

    /**
     * Verifies a movement that is missing, or posted at another location, fails with {@code NOT_FOUND}.
     */
    @Test
    void reversalRefusesAMovementItCannotFind() {
        UUID movementId = Ids.newId();
        ReversalCommand command = reversalCommand(movementId, null);
        runWork(OPERATION_REVERSE_MOVEMENT, command.idempotencyKey(), command);
        when(stockMovementRepo.findById(movementId)).thenReturn(Optional.empty());

        Throwable missing = catchThrowable(() -> stockPostingServiceImpl.reverse(command));

        assertFailure(missing, CommonErrorCode.NOT_FOUND,
                String.format(DETAIL_MOVEMENT_NOT_FOUND, movementId, LOCATION_ID));

        StockMovement elsewhere = original(draft(product.getId(), -WRITTEN_OFF), Ids.newId());
        ReversalCommand wrongLocation = reversalCommand(elsewhere.getId(), null);
        runWork(OPERATION_REVERSE_MOVEMENT, wrongLocation.idempotencyKey(), wrongLocation);
        when(stockMovementRepo.findById(elsewhere.getId())).thenReturn(Optional.of(elsewhere));

        Throwable other = catchThrowable(() -> stockPostingServiceImpl.reverse(wrongLocation));

        assertFailure(other, CommonErrorCode.NOT_FOUND,
                String.format(DETAIL_MOVEMENT_NOT_FOUND, elsewhere.getId(), LOCATION_ID));
        verifyNoInteractions(stockLedger);
    }

    /**
     * Verifies an opening and a reversal cannot be reversed, and the error names the type.
     */
    @Test
    void reversalRefusesAMovementThatIsNotAnAdjustmentOrWriteOff() {
        MovementDraft opening = new MovementDraft(product.getId(), MovementType.OPENING, QTY, baseUnit.getId(), QTY,
                UNIT_COST, null, null);

        for (MovementDraft notReversible : List.of(opening, draft(product.getId(), Ids.newId()))) {
            StockMovement original = original(notReversible);
            ReversalCommand command = reversalCommand(original.getId(), null);
            stubReversal(command, original);

            Throwable thrown = catchThrowable(() -> stockPostingServiceImpl.reverse(command));

            assertFailure(thrown, CommonErrorCode.CONFLICT,
                    String.format(DETAIL_NOT_REVERSIBLE, notReversible.type()));
        }
        verifyNoInteractions(stockLedger);
    }

    /**
     * Builds an opening command at the test location for {@code lines}.
     *
     * @param lines the lines
     * @return the command
     */
    private static OpeningCommand openingCommand(OpeningLine... lines) {
        return new OpeningCommand(LOCATION_ID, USER_ID, KEY, List.of(lines));
    }

    /**
     * Builds an opening line of {@code qty} of {@code unit} of the test product, costing {@code unitCost} each.
     *
     * @param unit     the unit
     * @param qty      the quantity
     * @param unitCost the cost of one, in kobo
     * @return the line
     */
    private OpeningLine openingLine(ProductUnit unit, long qty, long unitCost) {
        return new OpeningLine(product.getId(), unit.getId(), qty, unitCost);
    }

    /**
     * Builds a change of {@code qty} of {@code unit} of the test product at the test location.
     *
     * @param unit the unit
     * @param qty  the signed quantity
     * @return the change
     */
    private StockChange stockChange(ProductUnit unit, long qty) {
        return new StockChange(LOCATION_ID, USER_ID, KEY, product.getId(), unit.getId(), qty, REASON);
    }

    /**
     * Builds a reversal of {@code movementId} at the test location.
     *
     * @param movementId the movement
     * @param reason     why, or {@code null}
     * @return the command
     */
    private static ReversalCommand reversalCommand(UUID movementId, String reason) {
        return new ReversalCommand(LOCATION_ID, movementId, USER_ID, KEY, reason);
    }

    /**
     * Builds the ledger row of {@code draft} at the test location.
     *
     * @param draft the draft
     * @return the movement
     */
    private StockMovement original(MovementDraft draft) {
        return original(draft, LOCATION_ID);
    }

    /**
     * Builds the ledger row of {@code draft} at {@code locationId}.
     *
     * @param draft      the draft
     * @param locationId the location
     * @return the movement
     */
    private StockMovement original(MovementDraft draft, UUID locationId) {
        return movement(BUSINESS_ID, postingRequest(locationId, draft), draft, QTY);
    }

    /**
     * Makes the stores answer an opening of the test product with {@code heldElsewhere} base units held at other
     * locations, and no stock history here, running the idempotent work.
     *
     * @param command       the command
     * @param heldElsewhere the on-hand at other locations, or zero for none
     */
    private void stubOpening(OpeningCommand command, long heldElsewhere) {
        runWork(OPERATION_POST_OPENING, command.idempotencyKey(), command);
        when(locationRepo.findActiveStatus(LOCATION_ID)).thenReturn(Optional.of(true));
        when(productRepo.findWithUnitsForUpdate(List.of(product.getId()))).thenReturn(List.of(product));
        when(stockBalanceRepo.findProductIdsAt(LOCATION_ID, List.of(product.getId()))).thenReturn(Set.of());
        ProductOnHandView held = mock(ProductOnHandView.class);
        when(held.getProductId()).thenReturn(product.getId());
        when(held.getOnHand()).thenReturn(heldElsewhere);
        when(stockBalanceRepo.sumOnHand(List.of(product.getId()))).thenReturn(List.of(held));
        stubLedger();
    }

    /**
     * Makes the stores answer a change to the test product at an active test location, running the idempotent work.
     *
     * @param operation the idempotent operation
     * @param change    the change
     */
    private void stubChange(String operation, StockChange change) {
        runWork(operation, change.idempotencyKey(), change);
        when(locationRepo.findActiveStatus(LOCATION_ID)).thenReturn(Optional.of(true));
        when(productRepo.findWithUnitsById(product.getId())).thenReturn(Optional.of(product));
        stubLedger();
    }

    /**
     * Makes the movement store answer {@code original} and runs the idempotent work.
     *
     * @param command  the command
     * @param original the movement to reverse
     */
    private void stubReversal(ReversalCommand command, StockMovement original) {
        runWork(OPERATION_REVERSE_MOVEMENT, command.idempotencyKey(), command);
        when(stockMovementRepo.findById(original.getId())).thenReturn(Optional.of(original));
        stubLedger();
    }

    /**
     * Makes the ledger answer a post with one stored movement.
     */
    private void stubLedger() {
        StockMovement stored = original(draft(product.getId(), QTY));
        when(stockLedger.post(any(PostingRequest.class))).thenReturn(List.of(StoredMovement.from(stored)));
    }

    /**
     * Returns the request the service handed to the ledger.
     *
     * @return the request
     */
    private PostingRequest postedRequest() {
        ArgumentCaptor<PostingRequest> request = ArgumentCaptor.forClass(PostingRequest.class);
        verify(stockLedger).post(request.capture());
        return request.getValue();
    }

    /**
     * Makes {@code CommandIdempotency} run the work it is given, as it does for a first call.
     *
     * @param operation the idempotent operation
     * @param key       the request's key
     * @param command   the command
     */
    private void runWork(String operation, IdempotencyKey key, Object command) {
        stubIdempotency(operation, key, command)
                .thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(WORK_ARGUMENT).get());
    }

    /**
     * Starts a stub of the idempotent call for {@code operation}, {@code key} and {@code command}.
     *
     * @param operation the idempotent operation
     * @param key       the request's key
     * @param command   the command
     * @return the stubbing to complete
     */
    private OngoingStubbing<PostedMovements> stubIdempotency(String operation, IdempotencyKey key, Object command) {
        return when(commandIdempotency.call(eq(operation), eq(key), eq(command), eq(PostedMovements.class), any()));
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
