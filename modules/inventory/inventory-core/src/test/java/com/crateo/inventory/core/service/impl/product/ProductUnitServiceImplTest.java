package com.crateo.inventory.core.service.impl.product;

import static com.crateo.inventory.core.InventoryTestFixtures.BASE_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.CLOCK;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_QTY;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.product;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_BASE_UNIT_ALWAYS_ACTIVE;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PACK_QTY_TAKEN;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PRODUCT_CHANGED;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_TOO_MANY_PACK_UNITS;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_UNIT_NAME_TAKEN;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_UNIT_NOT_FOUND;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_PACK_UNITS;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_PACK_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.UX_PRODUCT_UNIT_BASE_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.UX_PRODUCT_UNIT_NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.inventory.core.component.ProductLoader;
import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.entity.ProductPriceChange;
import com.crateo.inventory.core.entity.ProductUnit;
import com.crateo.inventory.core.model.product.NewPackUnit;
import com.crateo.inventory.core.model.product.NewUnit;
import com.crateo.inventory.core.model.product.StoredProduct;
import com.crateo.inventory.core.model.product.StoredUnit;
import com.crateo.inventory.core.model.product.UnitEdit;
import com.crateo.inventory.core.model.product.UnitStatusChange;
import com.crateo.inventory.core.repo.ProductPriceChangeRepo;
import com.crateo.inventory.core.repo.ProductRepo;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.math.BigDecimal;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;

/**
 * Unit tests for {@code ProductUnitServiceImpl} with mocked repositories and a real {@code ProductLoader}: adding,
 * renaming, repricing and (de)activating units, the version check, the pack-unit cap, the base unit kept active, the
 * price log, and unit-index clashes turned into {@code CONFLICT}.
 */
class ProductUnitServiceImplTest {

    private static final UUID USER_ID = Ids.newId();
    private static final long OTHER_VERSION = VERSION + 1;
    private static final String NEW_PACK_NAME = "Pack";
    private static final String UNNORMALIZED_PACK_NAME = "  Pack \t ";
    private static final long NEW_PACK_QTY = 6L;
    private static final long NEW_PRICE = 720_000L;
    private static final String MYSQL_DUPLICATE_KEY = "Duplicate entry '%s' for key '%s'";
    private static final String SQL_STATE_CONSTRAINT = "23000";
    private static final int MYSQL_DUPLICATE_KEY_CODE = 1062;
    private static final String OTHER_CONSTRAINT = "ck_product_unit_sell_price";
    private static final String TABLE_PREFIX = "product_unit.";
    private static final String LOCK_FAILURE = "stale";
    private static final int THREE_UNITS = 3;

    private final ProductRepo productRepo = mock(ProductRepo.class);
    private final ProductPriceChangeRepo productPriceChangeRepo = mock(ProductPriceChangeRepo.class);
    private final ProductUnitServiceImpl productUnitServiceImpl = new ProductUnitServiceImpl(CLOCK, productRepo,
            productPriceChangeRepo, new ProductLoader(productRepo));

    private final Product product = product(Ids.newId());
    private final UUID productId = product.getId();

    /**
     * Makes the repo load the fixture product, at {@code VERSION}, with its base unit and one pack unit.
     */
    @BeforeEach
    void loadTheProduct() {
        when(productRepo.findWithUnitsById(productId)).thenReturn(Optional.of(product));
    }

    /**
     * Verifies {@code addUnit} adds an active pack unit with its name normalized, records the change on the product,
     * flushes, and returns the product with it; nothing goes to the price log.
     */
    @Test
    void addUnitAddsAnActivePackUnit() {
        StoredProduct saved = productUnitServiceImpl.addUnit(newPackUnit(VERSION, UNNORMALIZED_PACK_NAME));

        assertThat(saved.units()).hasSize(THREE_UNITS)
                .filteredOn(unit -> unit.baseQty() == NEW_PACK_QTY)
                .singleElement()
                .satisfies(unit -> {
                    assertThat(unit.name()).isEqualTo(NEW_PACK_NAME);
                    assertThat(unit.sellPrice()).isEqualTo(NEW_PRICE);
                    assertThat(unit.active()).isTrue();
                });
        assertTouched();
        verify(productRepo).flush();
        verify(productPriceChangeRepo, never()).save(any(ProductPriceChange.class));
    }

    /**
     * Verifies {@code addUnit} refuses a product read at another version with {@code CONFLICT}, before changing it.
     */
    @Test
    void addUnitRefusesAStaleVersion() {
        Throwable thrown = catchThrowable(() -> productUnitServiceImpl.addUnit(newPackUnit(OTHER_VERSION,
                NEW_PACK_NAME)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_PRODUCT_CHANGED, productId,
                OTHER_VERSION));
        assertThat(product.getUnits()).hasSize(THREE_UNITS - 1);
        verify(productRepo, never()).flush();
    }

    /**
     * Verifies {@code addUnit} refuses a product with {@code MAX_PACK_UNITS} active pack units with {@code CONFLICT}.
     */
    @Test
    void addUnitRefusesPastTheCap() {
        fillPackUnits();

        Throwable thrown = catchThrowable(() -> productUnitServiceImpl.addUnit(newPackUnit(VERSION,
                NEW_PACK_NAME)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_TOO_MANY_PACK_UNITS, productId,
                MAX_PACK_UNITS));
        verify(productRepo, never()).flush();
    }

    /**
     * Verifies {@code addUnit} turns a clash on the unit-name index, reported with a table prefix in any case, into
     * {@code CONFLICT} naming the normalized name, keeping the cause.
     */
    @Test
    void addUnitRefusesATakenName() {
        DataIntegrityViolationException clash = violation(TABLE_PREFIX + UX_PRODUCT_UNIT_NAME.toUpperCase());
        doThrow(clash).when(productRepo).flush();

        Throwable thrown = catchThrowable(() -> productUnitServiceImpl.addUnit(newPackUnit(VERSION,
                UNNORMALIZED_PACK_NAME)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_UNIT_NAME_TAKEN, productId,
                NEW_PACK_NAME));
        assertThat(thrown).hasCause(clash);
    }

    /**
     * Verifies {@code addUnit} turns a clash on the unit-quantity index into {@code CONFLICT} naming the quantity.
     */
    @Test
    void addUnitRefusesATakenQuantity() {
        doThrow(violation(UX_PRODUCT_UNIT_BASE_QTY)).when(productRepo).flush();

        Throwable thrown = catchThrowable(() -> productUnitServiceImpl.addUnit(newPackUnit(VERSION,
                NEW_PACK_NAME)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_PACK_QTY_TAKEN, productId,
                NEW_PACK_QTY));
    }

    /**
     * Verifies {@code addUnit} rethrows any other violation unchanged.
     */
    @Test
    void addUnitRethrowsOtherViolations() {
        DataIntegrityViolationException other = violation(OTHER_CONSTRAINT);
        doThrow(other).when(productRepo).flush();

        Throwable thrown = catchThrowable(() -> productUnitServiceImpl.addUnit(newPackUnit(VERSION,
                NEW_PACK_NAME)));

        assertThat(thrown).isSameAs(other);
    }

    /**
     * Verifies {@code addUnit} turns a change committed meanwhile into {@code CONFLICT}, keeping the cause.
     */
    @Test
    void addUnitRefusesARace() {
        OptimisticLockingFailureException race = new OptimisticLockingFailureException(LOCK_FAILURE);
        doThrow(race).when(productRepo).flush();

        Throwable thrown = catchThrowable(() -> productUnitServiceImpl.addUnit(newPackUnit(VERSION,
                NEW_PACK_NAME)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_PRODUCT_CHANGED, productId, VERSION));
        assertThat(thrown).hasCause(race);
    }

    /**
     * Verifies {@code updateUnit} renames and reprices the unit, records the change on the product, and logs the old
     * and new price against the unit.
     */
    @Test
    void updateUnitRenamesAndReprices() {
        ProductUnit packUnit = packUnit();

        StoredProduct saved = productUnitServiceImpl.updateUnit(edit(packUnit.getId(), UNNORMALIZED_PACK_NAME,
                NEW_PRICE));

        assertThat(storedUnit(saved, packUnit.getId())).satisfies(unit -> {
            assertThat(unit.name()).isEqualTo(NEW_PACK_NAME);
            assertThat(unit.sellPrice()).isEqualTo(NEW_PRICE);
        });
        assertTouched();
        ProductPriceChange change = loggedPriceChange();
        assertThat(change.getProductId()).isEqualTo(productId);
        assertThat(change.getUnitId()).isEqualTo(packUnit.getId());
        assertThat(change.getOldPrice()).isEqualByComparingTo(BigDecimal.valueOf(PACK_SELL_PRICE));
        assertThat(change.getNewPrice()).isEqualByComparingTo(BigDecimal.valueOf(NEW_PRICE));
        assertThat(change.getCreatedBy()).isEqualTo(USER_ID);
        verify(productRepo).flush();
    }

    /**
     * Verifies {@code updateUnit} logs a cleared price with no new value.
     */
    @Test
    void updateUnitLogsAClearedPrice() {
        ProductUnit packUnit = packUnit();

        productUnitServiceImpl.updateUnit(edit(packUnit.getId(), PACK_UNIT_NAME, null));

        assertThat(packUnit.getSellPrice()).isNull();
        ProductPriceChange change = loggedPriceChange();
        assertThat(change.getOldPrice()).isEqualByComparingTo(BigDecimal.valueOf(PACK_SELL_PRICE));
        assertThat(change.getNewPrice()).isNull();
    }

    /**
     * Verifies {@code updateUnit} logs a price set where none was, with no old value.
     */
    @Test
    void updateUnitLogsAFirstPrice() {
        ProductUnit packUnit = packUnit();
        packUnit.changeSellPrice(null);

        productUnitServiceImpl.updateUnit(edit(packUnit.getId(), PACK_UNIT_NAME, NEW_PRICE));

        ProductPriceChange change = loggedPriceChange();
        assertThat(change.getOldPrice()).isNull();
        assertThat(change.getNewPrice()).isEqualByComparingTo(BigDecimal.valueOf(NEW_PRICE));
    }

    /**
     * Verifies {@code updateUnit} with only a new name logs no price change.
     */
    @Test
    void updateUnitRenameLogsNoPrice() {
        ProductUnit packUnit = packUnit();

        productUnitServiceImpl.updateUnit(edit(packUnit.getId(), NEW_PACK_NAME, PACK_SELL_PRICE));

        assertThat(packUnit.getName()).isEqualTo(NEW_PACK_NAME);
        verify(productPriceChangeRepo, never()).save(any(ProductPriceChange.class));
        verify(productRepo).flush();
    }

    /**
     * Verifies {@code updateUnit} with the unit's own name and price changes nothing and flushes nothing.
     */
    @Test
    void updateUnitWithNoChangeIsANoOp() {
        StoredProduct saved = productUnitServiceImpl.updateUnit(edit(packUnit().getId(), PACK_UNIT_NAME,
                PACK_SELL_PRICE));

        assertThat(saved).isEqualTo(StoredProduct.from(product));
        assertThat(product.getUpdatedBy()).isNull();
        verify(productRepo, never()).flush();
        verify(productPriceChangeRepo, never()).save(any(ProductPriceChange.class));
    }

    /**
     * Verifies {@code updateUnit} of a unit the product does not have is {@code NOT_FOUND}.
     */
    @Test
    void updateUnitOfAnUnknownUnitIsNotFound() {
        UUID unitId = Ids.newId();

        Throwable thrown = catchThrowable(() -> productUnitServiceImpl.updateUnit(edit(unitId, NEW_PACK_NAME,
                null)));

        assertFailure(thrown, CommonErrorCode.NOT_FOUND, String.format(DETAIL_UNIT_NOT_FOUND, productId, unitId));
    }

    /**
     * Verifies {@code updateUnit} turns a clash on the unit-name index into {@code CONFLICT} naming the new name.
     */
    @Test
    void updateUnitRefusesATakenName() {
        doThrow(violation(UX_PRODUCT_UNIT_NAME)).when(productRepo).flush();

        Throwable thrown = catchThrowable(() -> productUnitServiceImpl.updateUnit(edit(packUnit().getId(),
                BASE_UNIT_NAME, PACK_SELL_PRICE)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_UNIT_NAME_TAKEN, productId,
                BASE_UNIT_NAME));
    }

    /**
     * Verifies {@code changeUnitStatus} deactivates a pack unit and records the change on the product.
     */
    @Test
    void changeUnitStatusDeactivatesAPackUnit() {
        ProductUnit packUnit = packUnit();

        StoredProduct saved = productUnitServiceImpl.changeUnitStatus(statusChange(packUnit.getId(), false));

        assertThat(storedUnit(saved, packUnit.getId()).active()).isFalse();
        assertTouched();
        verify(productRepo).flush();
    }

    /**
     * Verifies {@code changeUnitStatus} reactivates a pack unit when the product has room for it.
     */
    @Test
    void changeUnitStatusReactivatesAPackUnit() {
        ProductUnit packUnit = packUnit();
        packUnit.changeActive(false);

        productUnitServiceImpl.changeUnitStatus(statusChange(packUnit.getId(), true));

        assertThat(packUnit.isActive()).isTrue();
        verify(productRepo).flush();
    }

    /**
     * Verifies {@code changeUnitStatus} to the unit's own state changes nothing and flushes nothing.
     */
    @Test
    void changeUnitStatusToTheSameStateIsANoOp() {
        StoredProduct saved = productUnitServiceImpl.changeUnitStatus(statusChange(packUnit().getId(), true));

        assertThat(saved).isEqualTo(StoredProduct.from(product));
        assertThat(product.getUpdatedBy()).isNull();
        verify(productRepo, never()).flush();
    }

    /**
     * Verifies {@code changeUnitStatus} refuses to deactivate the base unit with {@code CONFLICT}.
     */
    @Test
    void changeUnitStatusKeepsTheBaseUnitActive() {
        ProductUnit baseUnit = product.getUnits().stream().filter(ProductUnit::isBase).findFirst().orElseThrow();

        Throwable thrown = catchThrowable(() -> productUnitServiceImpl.changeUnitStatus(statusChange(
                baseUnit.getId(), false)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_BASE_UNIT_ALWAYS_ACTIVE, productId));
        assertThat(baseUnit.isActive()).isTrue();
        verify(productRepo, never()).flush();
    }

    /**
     * Verifies {@code changeUnitStatus} refuses to reactivate a pack unit past {@code MAX_PACK_UNITS} active ones.
     */
    @Test
    void changeUnitStatusRefusesReactivationPastTheCap() {
        ProductUnit packUnit = packUnit();
        packUnit.changeActive(false);
        fillPackUnits();

        Throwable thrown = catchThrowable(() -> productUnitServiceImpl.changeUnitStatus(statusChange(
                packUnit.getId(), true)));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_TOO_MANY_PACK_UNITS, productId,
                MAX_PACK_UNITS));
        assertThat(packUnit.isActive()).isFalse();
    }

    /**
     * Verifies {@code changeUnitStatus} of a unit the product does not have is {@code NOT_FOUND}.
     */
    @Test
    void changeUnitStatusOfAnUnknownUnitIsNotFound() {
        UUID unitId = Ids.newId();

        Throwable thrown = catchThrowable(() -> productUnitServiceImpl.changeUnitStatus(statusChange(unitId,
                false)));

        assertFailure(thrown, CommonErrorCode.NOT_FOUND, String.format(DETAIL_UNIT_NOT_FOUND, productId, unitId));
    }

    /**
     * Gives the product active pack units up to {@code MAX_PACK_UNITS}, holding {@code MIN_PACK_QTY} and up, with
     * names that clash with none of its own.
     */
    private void fillPackUnits() {
        long missing = MAX_PACK_UNITS - product.activePackUnits();
        for (long qty = MIN_PACK_QTY; qty < MIN_PACK_QTY + missing; qty++) {
            product.addUnit(Ids.newId(), new NewUnit(String.valueOf(qty), qty, null));
        }
    }

    /**
     * Returns the fixture product's pack unit, {@code PACK_UNIT_NAME} of {@code PACK_QTY}.
     *
     * @return the pack unit
     */
    private ProductUnit packUnit() {
        return product.getUnits().stream().filter(unit -> unit.getBaseQty() == PACK_QTY).findFirst().orElseThrow();
    }

    /**
     * Asserts the change was recorded on the product, by {@code USER_ID} at {@code NOW}.
     */
    private void assertTouched() {
        assertThat(product.getUpdatedBy()).isEqualTo(USER_ID);
        assertThat(product.getUpdatedAt()).isEqualTo(NOW);
    }

    /**
     * Returns the one price change saved.
     *
     * @return the row
     */
    private ProductPriceChange loggedPriceChange() {
        ArgumentCaptor<ProductPriceChange> captor = ArgumentCaptor.forClass(ProductPriceChange.class);
        verify(productPriceChangeRepo).save(captor.capture());
        return captor.getValue();
    }

    /**
     * Builds the addition of a pack unit named {@code name}, of {@code NEW_PACK_QTY} at {@code NEW_PRICE}.
     *
     * @param version the version read
     * @param name    the unit's name, as sent
     * @return the addition
     */
    private NewPackUnit newPackUnit(long version, String name) {
        return new NewPackUnit(productId, version, USER_ID, new NewUnit(name, NEW_PACK_QTY, NEW_PRICE));
    }

    /**
     * Builds an edit of unit {@code unitId} at {@code VERSION} by {@code USER_ID}.
     *
     * @param unitId    the unit
     * @param name      the new name, as sent
     * @param sellPrice the new price, or {@code null} to clear it
     * @return the edit
     */
    private UnitEdit edit(UUID unitId, String name, Long sellPrice) {
        return new UnitEdit(productId, unitId, VERSION, USER_ID, name, sellPrice);
    }

    /**
     * Builds a status change of unit {@code unitId} at {@code VERSION} by {@code USER_ID}.
     *
     * @param unitId the unit
     * @param active the new state
     * @return the change
     */
    private UnitStatusChange statusChange(UUID unitId, boolean active) {
        return new UnitStatusChange(productId, unitId, VERSION, USER_ID, active);
    }

    /**
     * Returns unit {@code unitId} of {@code stored}.
     *
     * @param stored the product returned
     * @param unitId the unit
     * @return the unit
     */
    private static StoredUnit storedUnit(StoredProduct stored, UUID unitId) {
        return stored.units().stream().filter(unit -> unit.id().equals(unitId)).findFirst().orElseThrow();
    }

    /**
     * Builds the violation Spring reports when MySQL names {@code constraint} in a duplicate-key error, wrapping the
     * {@code SQLException} directly as it does on the real stack.
     *
     * @param constraint the constraint's name
     * @return the violation
     */
    private static DataIntegrityViolationException violation(String constraint) {
        String message = String.format(MYSQL_DUPLICATE_KEY, NEW_PACK_NAME, constraint);
        return new DataIntegrityViolationException(message,
                new SQLIntegrityConstraintViolationException(message, SQL_STATE_CONSTRAINT, MYSQL_DUPLICATE_KEY_CODE));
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
