package com.crateo.inventory.core;

import static com.crateo.inventory.core.InventoryTestFixtures.NOW;

import com.crateo.inventory.core.entity.StockMovement;
import com.crateo.inventory.core.enums.MovementType;
import com.crateo.inventory.core.model.stock.MovementDraft;
import com.crateo.inventory.core.model.stock.PostingRequest;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Shared values and builders for the stock ledger's tests: a reason, quantities, a cost, and drafts, posting requests
 * and movements built from them.
 */
public final class StockTestFixtures {

    public static final String REASON = "Counted on the shelf";
    public static final String LONG_REASON_CHARACTER = "r";
    public static final long QTY = 5L;
    public static final long ON_HAND = 10L;
    public static final BigDecimal UNIT_COST = new BigDecimal("1041.6667");

    /**
     * Not instantiable.
     */
    private StockTestFixtures() {
    }

    /**
     * Builds an adjustment draft of {@code qtyBase} base units of {@code productId}, entered as that many of a unit,
     * valued at {@code UNIT_COST}, with {@code REASON}.
     *
     * @param productId the product
     * @param qtyBase   the signed quantity
     * @return the draft
     */
    public static MovementDraft draft(UUID productId, long qtyBase) {
        return new MovementDraft(productId, MovementType.ADJUSTMENT, qtyBase, Ids.newId(), qtyBase, UNIT_COST, REASON,
                null);
    }

    /**
     * Builds a draft of {@code type} for {@code productId} reversing {@code reversesId}, or reversing none when it is
     * {@code null}.
     *
     * @param productId  the product
     * @param reversesId the movement reversed, or {@code null}
     * @return the draft
     */
    public static MovementDraft draft(UUID productId, @Nullable UUID reversesId) {
        return new MovementDraft(productId, MovementType.REVERSAL, QTY, Ids.newId(), QTY, UNIT_COST, null, reversesId);
    }

    /**
     * Builds a posting request at a new location by a new user under a new key, for {@code drafts}.
     *
     * @param drafts the movements
     * @return the request
     */
    public static PostingRequest postingRequest(MovementDraft... drafts) {
        return postingRequest(Ids.newId(), drafts);
    }

    /**
     * Builds a posting request at {@code locationId} by a new user under a new key, for {@code drafts}.
     *
     * @param locationId the location
     * @param drafts     the movements
     * @return the request
     */
    public static PostingRequest postingRequest(UUID locationId, MovementDraft... drafts) {
        return new PostingRequest(locationId, Ids.newId(), IdempotencyKey.of(Ids.newId()), List.of(drafts));
    }

    /**
     * Builds the ledger row of {@code draft} posted by {@code request} for {@code businessId} at {@code NOW}.
     *
     * @param businessId   the business
     * @param request      the request
     * @param draft        the draft
     * @param balanceAfter the on-hand it left
     * @return the movement
     */
    public static StockMovement movement(
            UUID businessId,
            PostingRequest request,
            MovementDraft draft,
            long balanceAfter
    ) {
        return new StockMovement(Ids.newId(), businessId, request, draft, balanceAfter, NOW);
    }
}
