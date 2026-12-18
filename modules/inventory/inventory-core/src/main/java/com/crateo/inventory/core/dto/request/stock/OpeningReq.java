package com.crateo.inventory.core.dto.request.stock;

import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_OPENING_LINES;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * Body of {@code POST /stock/openings}: the first count of some products at a location, each product once. Needs the
 * {@code Idempotency-Key} header.
 *
 * @param locationId the location counted
 * @param lines      the products counted
 */
public record OpeningReq(
        @NotNull UUID locationId,
        @NotEmpty @Size(max = MAX_OPENING_LINES) List<@NotNull @Valid OpeningLineReq> lines
) {
}
