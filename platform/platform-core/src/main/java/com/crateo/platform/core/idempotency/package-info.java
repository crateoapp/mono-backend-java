/**
 * Command idempotency: each module's {@code idempotency_record} table, which makes a repeated command (same tenant,
 * operation and {@code IdempotencyKey}) return the first result without running again. Non-null by default,
 * exceptions marked {@code @Nullable}.
 */
@NullMarked
package com.crateo.platform.core.idempotency;

import org.jspecify.annotations.NullMarked;
