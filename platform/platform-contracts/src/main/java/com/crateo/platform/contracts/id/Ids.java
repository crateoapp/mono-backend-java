package com.crateo.platform.contracts.id;

import com.github.f4b6a3.uuid.UuidCreator;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * The single source of primary-key IDs. IDs are UUIDv7 (time-ordered, so InnoDB inserts stay
 * sequential) and stored as {@code BINARY(16)}. Never use {@code UUID.randomUUID()} for keys.
 */
public final class Ids {

    /**
     * Prevents instantiation of this utility class.
     */
    private Ids() {
    }

    /**
     * Creates a new UUIDv7. Thread-safe; IDs created later sort after earlier ones (millisecond
     * precision, with a monotonic counter inside the same millisecond).
     *
     * @return a new version-7 {@link UUID}
     */
    public static @NonNull UUID newId() {
        return UuidCreator.getTimeOrderedEpoch();
    }
}
