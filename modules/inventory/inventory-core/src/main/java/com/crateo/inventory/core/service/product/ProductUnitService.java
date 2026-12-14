package com.crateo.inventory.core.service.product;

import com.crateo.inventory.core.model.product.NewPackUnit;
import com.crateo.inventory.core.model.product.StoredProduct;
import com.crateo.inventory.core.model.product.UnitEdit;
import com.crateo.inventory.core.model.product.UnitStatusChange;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Adds, renames, reprices and (de)activates the units of an existing product. Each change is checked against the
 * product's version and moves it on, so unit and product changes never overwrite each other. Unit names are stored
 * trimmed with single spaces; a unit's quantity never changes and units are never deleted.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface ProductUnitService {

    /**
     * Adds an active pack unit with a new UUIDv7 to product {@code newPackUnit.productId()} in one
     * {@code @InventoryTransactional} transaction, only if it is still at {@code newPackUnit.version()}.
     *
     * @param newPackUnit the product, the version read, the user and the unit
     * @return the product at its new version
     * @throws ConstraintViolationException when {@code newPackUnit} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current tenant has no such product;
     *                                      with {@code COMMON_CONFLICT} when it changed since the version read,
     *                                      already has {@code MAX_PACK_UNITS} active pack units, or has a unit with
     *                                      the name (ignoring case and accents) or the quantity, active or not
     */
    StoredProduct addUnit(@NotNull @Valid NewPackUnit newPackUnit);

    /**
     * Sets the name and selling price of unit {@code edit.unitId()} of product {@code edit.productId()} in one
     * {@code @InventoryTransactional} transaction, only if the product is still at {@code edit.version()}. A changed
     * price, set or cleared, is logged with the old and new value; a unit already so named and priced is returned as
     * it is.
     *
     * @param edit the product, the unit, the version read, the user, the name and the price
     * @return the product, at its new version if it changed
     * @throws ConstraintViolationException when {@code edit} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current tenant has no such product,
     *                                      or it has no such unit; with {@code COMMON_CONFLICT} when it changed since
     *                                      the version read, or another of its units has the name
     */
    StoredProduct updateUnit(@NotNull @Valid UnitEdit edit);

    /**
     * Deactivates or reactivates unit {@code change.unitId()} of product {@code change.productId()} in one
     * {@code @InventoryTransactional} transaction, only if the product is still at {@code change.version()}. A unit
     * already in the asked state is returned as it is.
     *
     * @param change the product, the unit, the version read, the user and the new state
     * @return the product, at its new version if it changed
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when the current tenant has no such product,
     *                                      or it has no such unit; with {@code COMMON_CONFLICT} when it changed since
     *                                      the version read, the unit is the base unit being deactivated, or a pack
     *                                      unit being reactivated would pass {@code MAX_PACK_UNITS} active ones
     */
    StoredProduct changeUnitStatus(@NotNull @Valid UnitStatusChange change);
}
