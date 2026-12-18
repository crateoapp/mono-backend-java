package com.crateo.inventory.core.service.stock;

import com.crateo.inventory.core.model.stock.BalanceQuery;
import com.crateo.inventory.core.model.stock.MovementQuery;
import com.crateo.inventory.core.model.stock.StoredBalance;
import com.crateo.inventory.core.model.stock.StoredMovement;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.page.CursorPage;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Reads the stock a location holds and the ledger behind it, in read-only {@code @InventoryTransactional}
 * transactions in the current tenant's scope.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface StockQueryService {

    /**
     * Lists the products {@code query.locationId()} holds a balance for, a page at a time, by creation of the balance
     * in the page's direction.
     *
     * @param query the location, the optional product and the page
     * @return the page
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when the cursor is invalid
     */
    CursorPage<StoredBalance> balances(@NotNull @Valid BalanceQuery query);

    /**
     * Lists the movements of one product at one location, a page at a time, newest first unless the page asks for
     * oldest first; each carries the on-hand it left.
     *
     * @param query the location, the product and the page
     * @return the page
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when the cursor is invalid
     */
    CursorPage<StoredMovement> movements(@NotNull @Valid MovementQuery query);
}
