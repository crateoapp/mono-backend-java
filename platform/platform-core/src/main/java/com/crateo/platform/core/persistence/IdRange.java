package com.crateo.platform.core.persistence;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * The IDs one page of an ID-paged list may hold: strictly between {@code lower} and {@code upper}. Built by
 * {@code IdCursors.bounds}.
 *
 * @param lower the exclusive lower bound
 * @param upper the exclusive upper bound
 */
public record IdRange(@NotNull UUID lower, @NotNull UUID upper) {
}
