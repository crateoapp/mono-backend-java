package com.crateo.storage.core.model;

import static com.crateo.storage.core.constant.FileConstants.LOGO_MAX_SIDE_PIXELS;
import static com.crateo.storage.core.constant.FileConstants.LOGO_MIN_SIDE_PIXELS;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ImageSize.fits}: both sides must be within the bounds, which are inclusive.
 */
class ImageSizeTest {

    private static final int MIN = LOGO_MIN_SIDE_PIXELS;
    private static final int MAX = LOGO_MAX_SIDE_PIXELS;

    /**
     * Verifies an image fits with both sides at either bound.
     */
    @Test
    void fitsAtTheBounds() {
        assertThat(new ImageSize(MIN, MIN).fits(MIN, MAX)).isTrue();
        assertThat(new ImageSize(MAX, MAX).fits(MIN, MAX)).isTrue();
        assertThat(new ImageSize(MIN, MAX).fits(MIN, MAX)).isTrue();
    }

    /**
     * Verifies an image does not fit when either side is below the minimum or above the maximum.
     */
    @Test
    void doesNotFitOutsideTheBounds() {
        assertThat(new ImageSize(MIN - 1, MAX).fits(MIN, MAX)).isFalse();
        assertThat(new ImageSize(MAX, MIN - 1).fits(MIN, MAX)).isFalse();
        assertThat(new ImageSize(MAX + 1, MIN).fits(MIN, MAX)).isFalse();
        assertThat(new ImageSize(MIN, MAX + 1).fits(MIN, MAX)).isFalse();
    }
}
