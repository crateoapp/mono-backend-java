package com.crateo.storage.core.component;

import static com.crateo.storage.core.StorageTestFixtures.LOGO_SIDE;
import static com.crateo.storage.core.StorageTestFixtures.PURPOSE;
import static com.crateo.storage.core.StorageTestFixtures.assertCrateoFailure;
import static com.crateo.storage.core.StorageTestFixtures.jpeg;
import static com.crateo.storage.core.StorageTestFixtures.png;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_JPEG;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_PNG;
import static com.crateo.storage.core.constant.FileConstants.DETAIL_FILE_TOO_LARGE;
import static com.crateo.storage.core.constant.FileConstants.DETAIL_IMAGE_SIZE;
import static com.crateo.storage.core.constant.FileConstants.DETAIL_IMAGE_UNREADABLE;
import static com.crateo.storage.core.constant.FileConstants.DETAIL_TYPE_NOT_ALLOWED;
import static com.crateo.storage.core.constant.FileConstants.IMAGEIO_FORMAT_PNG;
import static com.crateo.storage.core.constant.FileConstants.LOGO_MAX_BYTES;
import static com.crateo.storage.core.constant.FileConstants.LOGO_MAX_SIDE_PIXELS;
import static com.crateo.storage.core.constant.FileConstants.LOGO_MIN_SIDE_PIXELS;
import static com.crateo.storage.core.constant.FileConstants.MSG_NO_IMAGE_READER;
import static com.crateo.storage.core.constant.FileConstants.PNG_SIGNATURE_HEX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mockStatic;

import com.crateo.storage.api.StorageErrorCode;
import com.crateo.storage.api.enums.FilePurpose;
import com.crateo.storage.core.enums.FileVisibility;
import com.crateo.storage.core.model.CheckedFile;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/**
 * Unit tests for {@code BusinessLogoCheck} on real PNG and JPEG images: the size cap, the type read from the bytes,
 * images that cannot be read, and the side limits, including an image too wide to decode at all.
 */
class BusinessLogoCheckTest {

    private static final List<String> ALLOWED_TYPES = List.of(CONTENT_TYPE_PNG, CONTENT_TYPE_JPEG);
    private static final byte[] GIF = "GIF89a".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] PNG_SIGNATURE = HexFormat.of().parseHex(PNG_SIGNATURE_HEX);
    private static final byte[] GARBAGE = "not an image".getBytes(StandardCharsets.US_ASCII);
    private static final int HALF = 2;

    private final BusinessLogoCheck businessLogoCheck = new BusinessLogoCheck();

    /**
     * Verifies the check is the public {@code BUSINESS_LOGO} purpose's.
     */
    @Test
    void isThePublicLogoPurpose() {
        assertThat(businessLogoCheck.purpose()).isEqualTo(FilePurpose.BUSINESS_LOGO);
        assertThat(businessLogoCheck.visibility()).isEqualTo(FileVisibility.PUBLIC);
    }

    /**
     * Verifies a PNG and a JPEG are accepted with the type read from their bytes, as public files.
     */
    @Test
    void acceptsPngAndJpeg() {
        assertThat(businessLogoCheck.check(png(LOGO_SIDE, LOGO_SIDE)))
                .isEqualTo(new CheckedFile(CONTENT_TYPE_PNG, FileVisibility.PUBLIC));
        assertThat(businessLogoCheck.check(jpeg(LOGO_SIDE, LOGO_SIDE)))
                .isEqualTo(new CheckedFile(CONTENT_TYPE_JPEG, FileVisibility.PUBLIC));
    }

    /**
     * Verifies images whose sides sit exactly on {@code LOGO_MIN_SIDE_PIXELS} and {@code LOGO_MAX_SIDE_PIXELS} are
     * accepted.
     */
    @Test
    void acceptsSidesAtTheBounds() {
        assertThat(businessLogoCheck.check(png(LOGO_MIN_SIDE_PIXELS, LOGO_MAX_SIDE_PIXELS)).contentType())
                .isEqualTo(CONTENT_TYPE_PNG);
    }

    /**
     * Verifies a file over {@code LOGO_MAX_BYTES} is refused with {@code STORAGE_FILE_TOO_LARGE} before its type is
     * read.
     */
    @Test
    void refusesTooLarge() {
        byte[] content = new byte[LOGO_MAX_BYTES + 1];

        assertCrateoFailure(() -> businessLogoCheck.check(content), StorageErrorCode.FILE_TOO_LARGE,
                String.format(DETAIL_FILE_TOO_LARGE, PURPOSE, LOGO_MAX_BYTES, content.length));
    }

    /**
     * Verifies a file that is neither PNG nor JPEG is refused with {@code STORAGE_FILE_TYPE_NOT_ALLOWED}.
     */
    @Test
    void refusesOtherTypes() {
        assertCrateoFailure(() -> businessLogoCheck.check(GIF), StorageErrorCode.FILE_TYPE_NOT_ALLOWED,
                String.format(DETAIL_TYPE_NOT_ALLOWED, PURPOSE, ALLOWED_TYPES));
    }

    /**
     * Verifies a PNG signature followed by garbage, and a real PNG cut in half, are refused with
     * {@code STORAGE_FILE_INVALID}, keeping the reader's failure as the cause.
     */
    @Test
    void refusesUnreadableImages() {
        byte[] garbage = Arrays.copyOf(PNG_SIGNATURE, PNG_SIGNATURE.length + GARBAGE.length);
        System.arraycopy(GARBAGE, 0, garbage, PNG_SIGNATURE.length, GARBAGE.length);
        byte[] whole = png(LOGO_SIDE, LOGO_SIDE);
        byte[] truncated = Arrays.copyOf(whole, whole.length / HALF);
        String detail = String.format(DETAIL_IMAGE_UNREADABLE, PURPOSE);

        assertCrateoFailure(() -> businessLogoCheck.check(garbage), StorageErrorCode.FILE_INVALID, detail);
        assertCrateoFailure(() -> businessLogoCheck.check(truncated), StorageErrorCode.FILE_INVALID, detail);
        assertThatThrownBy(() -> businessLogoCheck.check(garbage)).hasCauseInstanceOf(Exception.class);
    }

    /**
     * Verifies an image with a side under {@code LOGO_MIN_SIDE_PIXELS} is refused with {@code STORAGE_FILE_INVALID}.
     */
    @Test
    void refusesTooSmall() {
        int narrow = LOGO_MIN_SIDE_PIXELS - 1;

        assertCrateoFailure(() -> businessLogoCheck.check(png(narrow, LOGO_SIDE)), StorageErrorCode.FILE_INVALID,
                String.format(DETAIL_IMAGE_SIZE, PURPOSE, LOGO_MIN_SIDE_PIXELS, LOGO_MAX_SIDE_PIXELS, narrow,
                        LOGO_SIDE));
    }

    /**
     * Verifies an image with a side over {@code LOGO_MAX_SIDE_PIXELS} is refused with {@code STORAGE_FILE_INVALID},
     * from its header alone.
     */
    @Test
    void refusesTooLargeSides() {
        int wide = LOGO_MAX_SIDE_PIXELS + 1;

        assertCrateoFailure(() -> businessLogoCheck.check(png(wide, LOGO_MIN_SIDE_PIXELS)),
                StorageErrorCode.FILE_INVALID, String.format(DETAIL_IMAGE_SIZE, PURPOSE, LOGO_MIN_SIDE_PIXELS,
                        LOGO_MAX_SIDE_PIXELS, wide, LOGO_MIN_SIDE_PIXELS));
    }

    /**
     * Verifies a JVM without an ImageIO reader for the detected type fails with {@code IllegalStateException}, a
     * deployment fault rather than a bad file.
     */
    @Test
    void failsWithoutAnImageReader() {
        byte[] content = png(LOGO_SIDE, LOGO_SIDE);
        try (MockedStatic<ImageIO> imageIo = mockStatic(ImageIO.class)) {
            imageIo.when(() -> ImageIO.getImageReadersByFormatName(IMAGEIO_FORMAT_PNG))
                    .thenReturn(Collections.<ImageReader>emptyIterator());

            assertThatThrownBy(() -> businessLogoCheck.check(content)).isInstanceOf(IllegalStateException.class)
                    .hasMessage(String.format(MSG_NO_IMAGE_READER, IMAGEIO_FORMAT_PNG));
        }
    }
}
