package com.crateo.inventory.core.util;

import static com.crateo.inventory.core.InventoryTestFixtures.PACK_QTY;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.InventoryTestFixtures.product;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_QTY_TOO_LARGE;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_UNIT_NOT_ACTIVE;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_BASE_QTY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.entity.ProductUnit;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StockQuantities}: the active unit of a product and the conversion of a quantity to base
 * units.
 */
class StockQuantitiesTest {

    private static final long PACKS = 3L;

    private final Product product = product(Ids.newId());
    private final ProductUnit packUnit = product.getUnits().get(1);

    /**
     * Verifies an active unit of the product is returned.
     */
    @Test
    void returnsAnActiveUnit() {
        assertThat(StockQuantities.requireUnit(product, packUnit.getId())).isSameAs(packUnit);
    }

    /**
     * Verifies an inactive unit, and a unit the product lacks, fail with {@code NOT_FOUND}.
     */
    @Test
    void refusesAnInactiveOrUnknownUnit() {
        packUnit.changeActive(false);
        UUID stranger = Ids.newId();

        assertNotFound(catchThrowable(() -> StockQuantities.requireUnit(product, packUnit.getId())),
                String.format(DETAIL_UNIT_NOT_ACTIVE, product.getId(), packUnit.getId()));
        assertNotFound(catchThrowable(() -> StockQuantities.requireUnit(product, stranger)),
                String.format(DETAIL_UNIT_NOT_ACTIVE, product.getId(), stranger));
    }

    /**
     * Verifies a positive and a negative quantity are multiplied by the unit's base quantity.
     */
    @Test
    void convertsToBaseUnits() {
        assertThat(StockQuantities.baseQtyOf(product, packUnit, PACKS)).isEqualTo(PACKS * PACK_QTY);
        assertThat(StockQuantities.baseQtyOf(product, packUnit, -PACKS)).isEqualTo(-PACKS * PACK_QTY);
    }

    /**
     * Verifies a result beyond {@code MAX_BASE_QTY} is rejected, and the largest allowed one is accepted.
     */
    @Test
    void refusesAQuantityTooLarge() {
        long largestPacks = MAX_BASE_QTY / PACK_QTY;

        assertThat(StockQuantities.baseQtyOf(product, packUnit, largestPacks)).isEqualTo(largestPacks * PACK_QTY);
        assertValidationFailure(() -> StockQuantities.baseQtyOf(product, packUnit, largestPacks + 1),
                String.format(DETAIL_QTY_TOO_LARGE, product.getId()));
    }

    /**
     * Asserts {@code thrown} is a {@code CrateoException} with {@code NOT_FOUND} and {@code detail}.
     *
     * @param thrown what the call threw
     * @param detail the expected detail
     */
    private static void assertNotFound(Throwable thrown, String detail) {
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.NOT_FOUND);
    }
}
