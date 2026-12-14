package com.crateo.storage.core.model;

import jakarta.validation.constraints.PositiveOrZero;

/**
 * An image's size in pixels, as its header states it.
 *
 * @param width  the width
 * @param height the height
 */
public record ImageSize(@PositiveOrZero int width, @PositiveOrZero int height) {

    /**
     * Checks whether both sides are within {@code min} and {@code max}, inclusive.
     *
     * @param min the smallest side allowed
     * @param max the largest side allowed
     * @return whether the image fits
     */
    public boolean fits(int min, int max) {
        return Math.min(width, height) >= min && Math.max(width, height) <= max;
    }
}
