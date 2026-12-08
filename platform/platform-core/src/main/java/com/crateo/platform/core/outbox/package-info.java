/**
 * The transactional outbox ({@code outbox_event}, published by Debezium) and the consumer-side record of processed
 * events ({@code processed_event}). Non-null by default, exceptions marked {@code @Nullable}.
 */
@NullMarked
package com.crateo.platform.core.outbox;

import org.jspecify.annotations.NullMarked;
