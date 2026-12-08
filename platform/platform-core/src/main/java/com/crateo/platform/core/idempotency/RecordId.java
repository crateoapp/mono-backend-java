package com.crateo.platform.core.idempotency;

import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.persistence.UuidBytes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * The primary key of one {@code idempotency_record} row. Built only by {@code CommandIdempotency} from arguments it has
 * already checked, so its constraints are documentation.
 *
 * @param tenant    the tenant
 * @param operation the operation
 * @param key       the idempotency key
 */
record RecordId(@NotNull TenantId tenant, @NotBlank String operation, @NotNull IdempotencyKey key) {

    /**
     * Returns the tenant as the 16 bytes stored in {@code business_id}.
     *
     * @return the bytes
     */
    byte[] businessId() {
        return UuidBytes.toBytes(tenant.value());
    }
}
