package com.crateo.inventory.core.dto.response.product;

import static com.crateo.inventory.core.InventoryTestFixtures.product;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.model.product.StoredProduct;
import com.crateo.inventory.core.model.product.StoredUnit;
import com.crateo.platform.contracts.id.Ids;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ProductRes.from} and {@code ProductUnitRes.from}: every field of the stored product and its
 * units reaches the body, and the cost only when it may be shown.
 */
class ProductResTest {

    private final StoredProduct stored = StoredProduct.from(product(Ids.newId()));

    /**
     * Verifies the body carries the product's details, cost, state, version, units in order and audit fields.
     */
    @Test
    void fromStoredProductWithCost() {
        ProductRes response = ProductRes.from(stored, true);

        List<ProductUnitRes> units = stored.units().stream().map(ProductResTest::unitBody).toList();
        assertThat(response).isEqualTo(new ProductRes(stored.id(), stored.sku(), stored.name(), stored.categoryId(),
                stored.barcode(), stored.vatClass(), stored.reorderPoint(), stored.currency(), stored.avgCost(),
                stored.active(), stored.version(), units, stored.createdAt(), stored.createdBy(), stored.updatedAt(),
                stored.updatedBy()));
    }

    /**
     * Verifies the body leaves the cost out when it may not be shown, and keeps everything else.
     */
    @Test
    void fromStoredProductWithoutCost() {
        ProductRes response = ProductRes.from(stored, false);

        assertThat(response.avgCost()).isNull();
        assertThat(response.sku()).isEqualTo(stored.sku());
        assertThat(response.units()).hasSameSizeAs(stored.units());
    }

    /**
     * Builds the body expected for {@code unit}, field by field.
     *
     * @param unit the stored unit
     * @return the body
     */
    private static ProductUnitRes unitBody(StoredUnit unit) {
        return new ProductUnitRes(unit.id(), unit.name(), unit.baseQty(), unit.sellPrice(), unit.active());
    }
}
