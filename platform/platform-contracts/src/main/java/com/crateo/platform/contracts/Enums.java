package com.crateo.platform.contracts;

import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Helpers for enums stored or queried by name, as entity columns and JPQL parameters hold them.
 */
public final class Enums {

    /**
     * Prevents instantiation of this utility class.
     */
    private Enums() {
    }

    /**
     * Returns {@code value}'s name, for an optional filter such as a status that may be left out.
     *
     * @param value the constant, or {@code null}
     * @return {@code value.name()}, or {@code null} when {@code value} is {@code null}
     */
    public static @Nullable String nameOrNull(@Nullable Enum<?> value) {
        return Objects.isNull(value) ? null : value.name();
    }
}
