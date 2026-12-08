package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.UUID_BYTES;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.nio.ByteBuffer;
import java.util.UUID;

/**
 * Converts UUIDs to and from the 16 bytes stored in a {@code BINARY(16)} column, most significant byte first, which is
 * also how Hibernate stores a {@code UUID} on MySQL. For plain JDBC code; entities let Hibernate do it. Static, so the
 * constraints are documentation and the {@code Guards} checks enforce them.
 */
public final class UuidBytes {

    /**
     * Not instantiable.
     */
    private UuidBytes() {
    }

    /**
     * Returns the 16 bytes of {@code id}, most significant first.
     *
     * @param id the UUID
     * @return its bytes
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code id} is null
     */
    public static byte[] toBytes(@NotNull UUID id) {
        Guards.requireNonNull(id, FIELD_ID);
        return ByteBuffer.allocate(UUID_BYTES)
                .putLong(id.getMostSignificantBits())
                .putLong(id.getLeastSignificantBits())
                .array();
    }

    /**
     * Returns the UUID stored as {@code bytes}.
     *
     * @param bytes exactly 16 bytes, most significant first
     * @return the UUID
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code bytes} is null or not 16 bytes long
     */
    public static UUID fromBytes(@NotNull byte[] bytes) {
        Guards.requireNonNull(bytes, FIELD_ID);
        Guards.requireBetween(bytes.length, UUID_BYTES, UUID_BYTES, FIELD_ID);
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        return new UUID(buffer.getLong(), buffer.getLong());
    }
}
