package com.crateo.inventory.core.repo;

import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.baseUnit;
import static com.crateo.inventory.core.InventoryTestFixtures.branch;
import static com.crateo.inventory.core.InventoryTestFixtures.productDetails;
import static com.crateo.platform.contracts.money.MoneyConstants.DEFAULT_CURRENCY;

import com.crateo.inventory.core.entity.Location;
import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.entity.StockBalance;
import com.crateo.inventory.core.model.product.ProductDetails;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.util.UUID;

/**
 * Saves the rows a stock balance or movement points to, so the stock repository tests can satisfy their foreign keys:
 * a location, a product and a balance, each in its business's tenant scope.
 */
final class StockRows {

    private static final String SKU_PREFIX = "SKU-";
    private static final String LOCATION_PREFIX = "Shop-";

    /**
     * Not instantiable.
     */
    private StockRows() {
    }

    /**
     * Saves an active location of {@code businessId}, named uniquely so a business can hold several.
     *
     * @param database   the inventory database
     * @param businessId the business
     * @return the location's ID
     */
    static UUID saveLocation(ModuleDatabase database, UUID businessId) {
        Location location = branch(businessId);
        Location named = new Location(location.getId(), NOW, location.getCreatedBy(), businessId, location.getType(),
                LOCATION_PREFIX + location.getId());
        LocationRepo locationRepo = database.repository(LocationRepo.class);
        database.inTransaction(TenantId.of(businessId), () -> locationRepo.saveAndFlush(named));
        return named.getId();
    }

    /**
     * Saves an active product of {@code businessId} with a base unit, a unique SKU and no barcode.
     *
     * @param database   the inventory database
     * @param businessId the business
     * @return the product's ID
     */
    static UUID saveProduct(ModuleDatabase database, UUID businessId) {
        UUID id = Ids.newId();
        ProductDetails details = productDetails();
        ProductDetails unique = new ProductDetails(SKU_PREFIX + id, details.name(),
                null, null, details.vatClass(), details.reorderPoint());
        Product product = new Product(id, NOW, Ids.newId(), businessId, DEFAULT_CURRENCY, unique, 0L);
        product.addUnit(Ids.newId(), baseUnit());
        ProductRepo productRepo = database.repository(ProductRepo.class);
        database.inTransaction(TenantId.of(businessId), () -> productRepo.saveAndFlush(product));
        return id;
    }

    /**
     * Saves a balance of {@code onHand} units of {@code productId} at {@code locationId} for {@code businessId}.
     *
     * @param database   the inventory database
     * @param businessId the business
     * @param locationId the location
     * @param productId  the product
     * @param onHand     the units held
     * @return the balance's ID
     */
    static UUID saveBalance(
            ModuleDatabase database,
            UUID businessId,
            UUID locationId,
            UUID productId,
            long onHand
    ) {
        StockBalance balance = new StockBalance(Ids.newId(), businessId, locationId, productId);
        balance.apply(onHand);
        StockBalanceRepo stockBalanceRepo = database.repository(StockBalanceRepo.class);
        database.inTransaction(TenantId.of(businessId), () -> stockBalanceRepo.saveAndFlush(balance));
        return balance.getId();
    }
}
