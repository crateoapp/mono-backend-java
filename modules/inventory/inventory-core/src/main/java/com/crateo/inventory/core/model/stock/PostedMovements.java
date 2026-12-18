package com.crateo.inventory.core.model.stock;

import java.util.List;
import org.jspecify.annotations.NonNull;

/**
 * The movements one request posted, in the order of its lines. The result a posting stores for its idempotency key.
 *
 * @param movements the ledger rows
 */
public record PostedMovements(@NonNull List<StoredMovement> movements) {
}
