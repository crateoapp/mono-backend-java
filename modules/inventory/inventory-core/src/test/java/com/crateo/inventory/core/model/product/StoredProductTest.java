package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.InventoryTestFixtures.BARCODE;
import static com.crateo.inventory.core.InventoryTestFixtures.BASE_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.BASE_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.COST_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_QTY;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_SELL_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.PACK_UNIT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.PRODUCT_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.REORDER_POINT;
import static com.crateo.inventory.core.InventoryTestFixtures.SKU;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.baseUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.packUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.productDetails;
import static com.crateo.inventory.core.constant.product.ProductConstants.BASE_UNIT_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.COST_SCALE;
import static com.crateo.platform.contracts.money.MoneyConstants.DEFAULT_CURRENCY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.inventory.core.entity.Product;
import com.crateo.platform.contracts.tax.VatClass;
import com.crateo.platform.contracts.id.Ids;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StoredProduct.from} and {@code StoredUnit.from}: every field reaches the records, units come
 * smallest first, and the unit list can't be changed.
 */
class StoredProductTest {

    private static final Instant LATER = NOW.plusSeconds(60);

    /**
     * Verifies a new product maps every field, with its units ordered by quantity whatever order they were added in.
     */
    @Test
    void fromNewProduct() {
        UUID packId = Ids.newId();
        UUID baseId = Ids.newId();
        Product product = new Product(Ids.newId(), NOW, Ids.newId(), Ids.newId(), DEFAULT_CURRENCY, productDetails(),
                COST_PRICE);
        product.addUnit(packId, packUnit());
        product.addUnit(baseId, baseUnit());

        StoredProduct stored = StoredProduct.from(product);

        List<StoredUnit> units = List.of(new StoredUnit(baseId, BASE_UNIT_NAME, BASE_UNIT_QTY, BASE_SELL_PRICE, true),
                new StoredUnit(packId, PACK_UNIT_NAME, PACK_QTY, PACK_SELL_PRICE, true));
        assertThat(stored).isEqualTo(new StoredProduct(product.getId(), SKU, PRODUCT_NAME, null, BARCODE,
                VatClass.STANDARD, REORDER_POINT, DEFAULT_CURRENCY.getCurrencyCode(),
                BigDecimal.valueOf(COST_PRICE).setScale(COST_SCALE), true, VERSION, units, NOW,
                product.getCreatedBy(), NOW, null));
    }

    /**
     * Verifies a changed product maps with its new state, the user who changed it and when.
     */
    @Test
    void fromChangedProduct() {
        Product product = new Product(Ids.newId(), NOW, Ids.newId(), Ids.newId(), DEFAULT_CURRENCY, productDetails(),
                COST_PRICE);
        UUID updatedBy = Ids.newId();
        product.changeActive(false, updatedBy, LATER);

        StoredProduct stored = StoredProduct.from(product);

        assertThat(stored.active()).isFalse();
        assertThat(stored.units()).isEmpty();
        assertThat(stored.updatedAt()).isEqualTo(LATER);
        assertThat(stored.updatedBy()).isEqualTo(updatedBy);
    }

    /**
     * Verifies the record copies its unit list, so neither the caller's list nor a reader can change it.
     */
    @Test
    void copiesTheUnits() {
        List<StoredUnit> units = new ArrayList<>(List.of(new StoredUnit(Ids.newId(), BASE_UNIT_NAME, BASE_UNIT_QTY,
                null, true)));
        StoredProduct stored = new StoredProduct(Ids.newId(), SKU, PRODUCT_NAME, null, null, VatClass.EXEMPT,
                REORDER_POINT, DEFAULT_CURRENCY.getCurrencyCode(), BigDecimal.ZERO, true, VERSION, units, NOW,
                Ids.newId(), NOW, null);

        units.clear();

        assertThat(stored.units()).extracting(StoredUnit::name).containsExactly(BASE_UNIT_NAME);
        assertThat(catchThrowable(() -> stored.units().clear())).isInstanceOf(UnsupportedOperationException.class);
    }
}
