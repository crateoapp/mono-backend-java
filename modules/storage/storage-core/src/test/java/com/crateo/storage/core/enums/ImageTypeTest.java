package com.crateo.storage.core.enums;

import static com.crateo.storage.core.StorageTestFixtures.LOGO_SIDE;
import static com.crateo.storage.core.StorageTestFixtures.jpeg;
import static com.crateo.storage.core.StorageTestFixtures.png;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_JPEG;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_PNG;
import static com.crateo.storage.core.constant.FileConstants.IMAGEIO_FORMAT_JPEG;
import static com.crateo.storage.core.constant.FileConstants.IMAGEIO_FORMAT_PNG;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ImageType}: a type is recognised by its leading bytes, whatever else the file holds.
 */
class ImageTypeTest {

    /** A GIF's leading bytes: a real image type that is not accepted. */
    private static final byte[] GIF = "GIF89a".getBytes(StandardCharsets.US_ASCII);
    /** The first two bytes of a JPEG signature only, shorter than any signature. */
    private static final byte[] TRUNCATED_JPEG = {(byte) 0xff, (byte) 0xd8};

    /**
     * Verifies real PNG and JPEG files are recognised, with their content type and ImageIO format.
     */
    @Test
    void detectsPngAndJpeg() {
        assertThat(ImageType.detect(png(LOGO_SIDE, LOGO_SIDE))).contains(ImageType.PNG);
        assertThat(ImageType.detect(jpeg(LOGO_SIDE, LOGO_SIDE))).contains(ImageType.JPEG);
        assertThat(ImageType.PNG.contentType()).isEqualTo(CONTENT_TYPE_PNG);
        assertThat(ImageType.PNG.imageIoFormat()).isEqualTo(IMAGEIO_FORMAT_PNG);
        assertThat(ImageType.JPEG.contentType()).isEqualTo(CONTENT_TYPE_JPEG);
        assertThat(ImageType.JPEG.imageIoFormat()).isEqualTo(IMAGEIO_FORMAT_JPEG);
    }

    /**
     * Verifies another type, and content shorter than a signature, are not recognised.
     */
    @Test
    void detectsNothingElse() {
        assertThat(ImageType.detect(GIF)).isEmpty();
        assertThat(ImageType.detect(TRUNCATED_JPEG)).isEmpty();
    }
}
