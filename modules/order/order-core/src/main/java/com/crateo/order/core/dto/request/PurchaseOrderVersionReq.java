package com.crateo.order.core.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Body of the routes that send or cancel a purchase order.
 *
 * @param version the version the caller last read; a change on top of a newer one is refused
 */
public record PurchaseOrderVersionReq(@NotNull @PositiveOrZero Long version) {
}
