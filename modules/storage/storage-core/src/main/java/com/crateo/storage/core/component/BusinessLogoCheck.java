package com.crateo.storage.core.component;

import static com.crateo.storage.core.constant.FileConstants.DETAIL_FILE_TOO_LARGE;
import static com.crateo.storage.core.constant.FileConstants.DETAIL_IMAGE_SIZE;
import static com.crateo.storage.core.constant.FileConstants.DETAIL_IMAGE_UNREADABLE;
import static com.crateo.storage.core.constant.FileConstants.DETAIL_TYPE_NOT_ALLOWED;
import static com.crateo.storage.core.constant.FileConstants.FIRST_IMAGE;
import static com.crateo.storage.core.constant.FileConstants.LOGO_MAX_BYTES;
import static com.crateo.storage.core.constant.FileConstants.LOGO_MAX_SIDE_PIXELS;
import static com.crateo.storage.core.constant.FileConstants.LOGO_MIN_SIDE_PIXELS;
import static com.crateo.storage.core.constant.FileConstants.MSG_NO_IMAGE_READER;

import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.storage.api.StorageErrorCode;
import com.crateo.storage.api.enums.FilePurpose;
import com.crateo.storage.core.enums.FileVisibility;
import com.crateo.storage.core.enums.ImageType;
import com.crateo.storage.core.model.CheckedFile;
import com.crateo.storage.core.model.ImageSize;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.stereotype.Component;

/**
 * Accepts a business logo, public since it appears on invoices: a PNG or JPEG of at most {@code LOGO_MAX_BYTES},
 * {@code LOGO_MIN_SIDE_PIXELS} to {@code LOGO_MAX_SIDE_PIXELS} on each side, that decodes in full. The size is read
 * from the image's header first, so an image claiming huge sides (a decompression bomb) is refused before any pixels
 * are decoded.
 */
@Component
public class BusinessLogoCheck implements FileCheck {

    private static final List<String> ALLOWED_TYPES =
            Arrays.stream(ImageType.values()).map(ImageType::contentType).toList();

    @Override
    public FilePurpose purpose() {
        return FilePurpose.BUSINESS_LOGO;
    }

    @Override
    public FileVisibility visibility() {
        return FileVisibility.PUBLIC;
    }

    @Override
    public CheckedFile check(byte[] content) {
        if (content.length > LOGO_MAX_BYTES) {
            throw new CrateoException(StorageErrorCode.FILE_TOO_LARGE,
                    String.format(DETAIL_FILE_TOO_LARGE, purpose(), LOGO_MAX_BYTES, content.length));
        }
        ImageType type = ImageType.detect(content).orElseThrow(() -> new CrateoException(
                StorageErrorCode.FILE_TYPE_NOT_ALLOWED,
                String.format(DETAIL_TYPE_NOT_ALLOWED, purpose(), ALLOWED_TYPES)));
        ImageSize size = readImage(type, content);
        if (!size.fits(LOGO_MIN_SIDE_PIXELS, LOGO_MAX_SIDE_PIXELS)) {
            throw new CrateoException(StorageErrorCode.FILE_INVALID, String.format(DETAIL_IMAGE_SIZE, purpose(),
                    LOGO_MIN_SIDE_PIXELS, LOGO_MAX_SIDE_PIXELS, size.width(), size.height()));
        }
        return new CheckedFile(type.contentType(), visibility());
    }

    /**
     * Reads the image's size from its header and, only if no side exceeds {@code LOGO_MAX_SIDE_PIXELS}, decodes it in
     * full to prove it is intact.
     *
     * @param type    the type its bytes start with
     * @param content the file's bytes
     * @return the size its header states
     * @throws CrateoException with {@code STORAGE_FILE_INVALID} when the image cannot be read, with the cause kept
     */
    private ImageSize readImage(ImageType type, byte[] content) {
        ImageReader reader = imageReader(type);
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(content))) {
            reader.setInput(input, true, true);
            ImageSize size = new ImageSize(reader.getWidth(FIRST_IMAGE), reader.getHeight(FIRST_IMAGE));
            if (Math.max(size.width(), size.height()) <= LOGO_MAX_SIDE_PIXELS) {
                reader.read(FIRST_IMAGE);
            }
            return size;
        } catch (IOException | RuntimeException e) {
            throw new CrateoException(StorageErrorCode.FILE_INVALID, String.format(DETAIL_IMAGE_UNREADABLE, purpose()),
                    e);
        } finally {
            reader.dispose();
        }
    }

    /**
     * Returns a new ImageIO reader for {@code type}; the JDK ships readers for PNG and JPEG.
     *
     * @param type the image type
     * @return the reader
     * @throws IllegalStateException when the JVM has no reader for it
     */
    private static ImageReader imageReader(ImageType type) {
        Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName(type.imageIoFormat());
        if (!readers.hasNext()) {
            throw new IllegalStateException(String.format(MSG_NO_IMAGE_READER, type.imageIoFormat()));
        }
        return readers.next();
    }
}
