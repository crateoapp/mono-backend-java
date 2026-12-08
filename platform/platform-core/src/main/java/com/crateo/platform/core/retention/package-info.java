/**
 * The nightly retention job: deletes expired rows of each module's {@code outbox_event}, {@code processed_event} and
 * {@code idempotency_record}, one module at a time under a MySQL lock. Non-null by default, exceptions marked
 * {@code @Nullable}.
 */
@NullMarked
package com.crateo.platform.core.retention;

import org.jspecify.annotations.NullMarked;
