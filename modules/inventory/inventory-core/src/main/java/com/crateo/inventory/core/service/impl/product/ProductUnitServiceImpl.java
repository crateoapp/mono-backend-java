package com.crateo.inventory.core.service.impl.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_BASE_UNIT_ALWAYS_ACTIVE;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PACK_QTY_TAKEN;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_TOO_MANY_PACK_UNITS;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_UNIT_NAME_TAKEN;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_UNIT_NOT_FOUND;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_PACK_UNITS;
import static com.crateo.inventory.core.constant.product.ProductConstants.UX_PRODUCT_UNIT_BASE_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.UX_PRODUCT_UNIT_NAME;

import com.crateo.inventory.core.component.ProductLoader;
import com.crateo.inventory.core.config.InventoryTransactional;
import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.entity.ProductPriceChange;
import com.crateo.inventory.core.entity.ProductUnit;
import com.crateo.inventory.core.model.product.NewPackUnit;
import com.crateo.inventory.core.model.product.NewUnit;
import com.crateo.inventory.core.model.product.PriceChange;
import com.crateo.inventory.core.model.product.StoredProduct;
import com.crateo.inventory.core.model.product.UnitEdit;
import com.crateo.inventory.core.model.product.UnitStatusChange;
import com.crateo.inventory.core.repo.ProductPriceChangeRepo;
import com.crateo.inventory.core.repo.ProductRepo;
import com.crateo.inventory.core.service.product.ProductUnitService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.persistence.ConstraintNames;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

/**
 * {@code ProductUnitService} over {@code ProductRepo} and {@code ProductPriceChangeRepo}. Each change loads the
 * product with its units through {@code ProductLoader} (one query), changes the unit, records the change on the
 * product so its version moves on, and flushes it with any price change row. A clash on a unit index or a concurrent
 * change surfaces inside the method as a {@code 409}.
 */
@Service
public class ProductUnitServiceImpl implements ProductUnitService {

    private static final Logger log = LoggerFactory.getLogger(ProductUnitServiceImpl.class);

    private final Clock clock;
    private final ProductRepo productRepo;
    private final ProductPriceChangeRepo productPriceChangeRepo;
    private final ProductLoader productLoader;

    /**
     * Creates the service.
     *
     * @param clock                  the clock for change times
     * @param productRepo            the product store, flushed after each change
     * @param productPriceChangeRepo the price history
     * @param productLoader          loads a product with its units and checks its version
     */
    public ProductUnitServiceImpl(
            Clock clock,
            ProductRepo productRepo,
            ProductPriceChangeRepo productPriceChangeRepo,
            ProductLoader productLoader
    ) {
        this.clock = clock;
        this.productRepo = productRepo;
        this.productPriceChangeRepo = productPriceChangeRepo;
        this.productLoader = productLoader;
    }

    @Override
    @InventoryTransactional
    public StoredProduct addUnit(NewPackUnit newPackUnit) {
        UUID productId = newPackUnit.productId();
        Product product = productLoader.currentAt(productId, newPackUnit.version());
        requirePackRoom(product);
        NewUnit unit = newPackUnit.unit().normalized();
        UUID unitId = Ids.newId();
        product.addUnit(unitId, unit);
        product.touch(newPackUnit.updatedBy(), clock.instant());
        flush(product, newPackUnit.version(), unit.name(), unit.baseQty());
        log.info("Added unit {} ({}) of {} to product {} ({}) as version {} by user {}", unitId, unit.name(),
                unit.baseQty(), productId, product.getName(), product.getVersion(), newPackUnit.updatedBy());
        return StoredProduct.from(product);
    }

    @Override
    @InventoryTransactional
    public StoredProduct updateUnit(UnitEdit edit) {
        Product product = productLoader.currentAt(edit.productId(), edit.version());
        ProductUnit unit = requireUnit(product, edit.unitId());
        String name = edit.normalizedName();
        Long oldPrice = unit.getSellPrice();
        boolean priceChanged = !Objects.equals(oldPrice, edit.sellPrice());
        if (name.equals(unit.getName()) && !priceChanged) {
            return StoredProduct.from(product);
        }
        Instant now = clock.instant();
        unit.rename(name);
        unit.changeSellPrice(edit.sellPrice());
        product.touch(edit.updatedBy(), now);
        if (priceChanged) {
            PriceChange priceChange = new PriceChange(product.getId(), unit.getId(), priceOf(oldPrice),
                    priceOf(edit.sellPrice()));
            productPriceChangeRepo.save(new ProductPriceChange(Ids.newId(), now, edit.updatedBy(),
                    product.getBusinessId(), priceChange));
        }
        flush(product, edit.version(), name, unit.getBaseQty());
        log.info("Saved unit {} ({}) of product {} ({}) as version {} by user {}", unit.getId(), name,
                product.getId(), product.getName(), product.getVersion(), edit.updatedBy());
        return StoredProduct.from(product);
    }

    @Override
    @InventoryTransactional
    public StoredProduct changeUnitStatus(UnitStatusChange change) {
        Product product = productLoader.currentAt(change.productId(), change.version());
        ProductUnit unit = requireUnit(product, change.unitId());
        if (unit.isActive() == change.active()) {
            return StoredProduct.from(product);
        }
        if (unit.isBase()) {
            throw new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_BASE_UNIT_ALWAYS_ACTIVE,
                    product.getId()));
        }
        if (change.active()) {
            requirePackRoom(product);
        }
        unit.changeActive(change.active());
        product.touch(change.updatedBy(), clock.instant());
        flush(product, change.version(), unit.getName(), unit.getBaseQty());
        log.info("Set unit {} ({}) of product {} ({}) active={} as version {} by user {}", unit.getId(),
                unit.getName(), product.getId(), product.getName(), change.active(), product.getVersion(),
                change.updatedBy());
        return StoredProduct.from(product);
    }

    /**
     * Flushes the changes to {@code product} and its units, turning a unit-index clash or a concurrent change into a
     * {@code COMMON_CONFLICT}.
     *
     * @param product the changed product
     * @param version the version the caller read
     * @param name    the name of the unit changed, for the error
     * @param baseQty the quantity of the unit changed, for the error
     * @throws CrateoException with {@code COMMON_CONFLICT} on a clash or a concurrent change
     */
    private void flush(Product product, long version, String name, long baseQty) {
        try {
            productRepo.flush();
        } catch (DataIntegrityViolationException e) {
            throw clash(baseQty, name, product.getId(), e);
        } catch (OptimisticLockingFailureException e) {
            throw productLoader.changed(product.getId(), version, e);
        }
    }

    /**
     * Returns {@code product}'s unit {@code unitId}.
     *
     * @param product the product
     * @param unitId  the unit
     * @return the unit
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when the product has no such unit
     */
    private static ProductUnit requireUnit(Product product, UUID unitId) {
        return product.findUnit(unitId).orElseThrow(() -> new CrateoException(CommonErrorCode.NOT_FOUND,
                String.format(DETAIL_UNIT_NOT_FOUND, product.getId(), unitId)));
    }

    /**
     * Checks {@code product} has room for one more active pack unit.
     *
     * @param product the product
     * @throws CrateoException with {@code COMMON_CONFLICT} when it already has {@code MAX_PACK_UNITS} active ones
     */
    private static void requirePackRoom(Product product) {
        if (product.activePackUnits() >= MAX_PACK_UNITS) {
            throw new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_TOO_MANY_PACK_UNITS,
                    product.getId(), MAX_PACK_UNITS));
        }
    }

    /**
     * Turns a unique-index violation on a unit's name or quantity into {@code COMMON_CONFLICT} naming the value; any
     * other violation is returned as it is, to be thrown on.
     *
     * @param baseQty   the unit's quantity
     * @param name      the unit's normalized name
     * @param productId the product
     * @param e         the violation
     * @return the error to throw
     */
    private static RuntimeException clash(
            long baseQty,
            String name,
            UUID productId,
            DataIntegrityViolationException e
    ) {
        String constraint = ConstraintNames.of(e).orElse(StringUtils.EMPTY);
        if (Strings.CI.endsWith(constraint, UX_PRODUCT_UNIT_NAME)) {
            return new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_UNIT_NAME_TAKEN, productId,
                    name), e);
        }
        if (Strings.CI.endsWith(constraint, UX_PRODUCT_UNIT_BASE_QTY)) {
            return new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_PACK_QTY_TAKEN, productId,
                    baseQty), e);
        }
        return e;
    }

    /**
     * Returns {@code kobo} as the price history stores it.
     *
     * @param kobo the price, in kobo, or {@code null} when none is set
     * @return the price, or {@code null}
     */
    private static @Nullable BigDecimal priceOf(@Nullable Long kobo) {
        return Objects.isNull(kobo) ? null : BigDecimal.valueOf(kobo);
    }
}
