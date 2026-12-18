package com.crateo.inventory.core.repo;

import static com.crateo.inventory.core.constant.InventoryConstants.INVENTORY_CORE_PACKAGE;
import static com.crateo.inventory.core.constant.InventoryConstants.INVENTORY_MODULE;

import com.crateo.inventory.core.entity.Category;
import com.crateo.inventory.core.entity.Location;
import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.entity.ProductPriceChange;
import com.crateo.inventory.core.entity.ProductUnit;
import com.crateo.inventory.core.entity.StockBalance;
import com.crateo.inventory.core.entity.StockMovement;
import com.crateo.inventory.core.entity.StockTransfer;
import com.crateo.inventory.core.entity.StockTransferLine;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.util.List;

/**
 * The one inventory {@code ModuleDatabase} every inventory repository integration test shares, started on first use.
 * Its entities are listed children first, so {@code deleteAll} never breaks a foreign key.
 */
final class InventoryDatabase {

    private static final List<Class<?>> ENTITIES_CHILDREN_FIRST = List.of(StockTransferLine.class,
            StockTransfer.class, StockMovement.class, StockBalance.class, ProductPriceChange.class,
            ProductUnit.class, Product.class, Category.class, Location.class);

    private static final ModuleDatabase INSTANCE =
            ModuleDatabase.start(INVENTORY_MODULE, INVENTORY_CORE_PACKAGE, ENTITIES_CHILDREN_FIRST);

    /**
     * Not instantiable.
     */
    private InventoryDatabase() {
    }

    /**
     * Returns the shared inventory database, starting it on first use.
     *
     * @return the database
     */
    static ModuleDatabase get() {
        return INSTANCE;
    }
}
