package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_ONE_REVERSAL_ONLY;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_PRODUCT_REPEATED;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_DRAFTS;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * What {@code StockLedger} posts in one go: movements at one location, for one user, under one request's key.
 *
 * @param locationId     the location
 * @param userId         the user posting
 * @param idempotencyKey the key of the request, kept on each movement
 * @param drafts         the movements, at most one per product and at most one of them a reversal
 */
public record PostingRequest(
        @NotNull UUID locationId,
        @NotNull UUID userId,
        @NotNull IdempotencyKey idempotencyKey,
        @NotEmpty List<@NotNull @Valid MovementDraft> drafts
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a value is null, {@code drafts} is empty,
     *                         two drafts are for one product, or more than one draft reverses a movement
     */
    public PostingRequest {
        Guards.requireNonNull(locationId, FIELD_LOCATION_ID);
        Guards.requireNonNull(userId, FIELD_CREATED_BY);
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(drafts, FIELD_DRAFTS);
        Guards.requireAtLeast(drafts.size(), 1, FIELD_DRAFTS);
        requireOneDraftPerProduct(drafts);
        if (drafts.stream().filter(draft -> Objects.nonNull(draft.reversesId())).count() > 1) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED, DETAIL_ONE_REVERSAL_ONLY);
        }
    }

    /**
     * Checks that no two of {@code drafts} are for one product. O(n) with a set.
     *
     * @param drafts the drafts
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when two are for one product
     */
    private static void requireOneDraftPerProduct(List<MovementDraft> drafts) {
        Set<UUID> seen = new HashSet<>();
        for (MovementDraft draft : drafts) {
            if (!seen.add(draft.productId())) {
                throw new CrateoException(CommonErrorCode.VALIDATION_FAILED, String.format(DETAIL_PRODUCT_REPEATED,
                        draft.productId()));
            }
        }
    }
}
