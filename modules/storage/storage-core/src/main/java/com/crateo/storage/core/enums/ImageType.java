package com.crateo.storage.core.enums;

import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_JPEG;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_PNG;
import static com.crateo.storage.core.constant.FileConstants.IMAGEIO_FORMAT_JPEG;
import static com.crateo.storage.core.constant.FileConstants.IMAGEIO_FORMAT_PNG;
import static com.crateo.storage.core.constant.FileConstants.JPEG_SIGNATURE_HEX;
import static com.crateo.storage.core.constant.FileConstants.PNG_SIGNATURE_HEX;

import java.util.Arrays;
import java.util.HexFormat;
import java.util.Optional;

/**
 * The image types StorageModule accepts, each recognised by the bytes it starts with rather than by a name or a
 * header the client sends.
 */
public enum ImageType {

    PNG(CONTENT_TYPE_PNG, IMAGEIO_FORMAT_PNG, PNG_SIGNATURE_HEX),
    JPEG(CONTENT_TYPE_JPEG, IMAGEIO_FORMAT_JPEG, JPEG_SIGNATURE_HEX);

    private final String contentType;
    private final String imageIoFormat;
    private final byte[] signature;

    /**
     * Creates an image type.
     *
     * @param contentType   its media type
     * @param imageIoFormat the ImageIO format name that reads it
     * @param signatureHex  the bytes every file of this type starts with, in hex
     */
    ImageType(String contentType, String imageIoFormat, String signatureHex) {
        this.contentType = contentType;
        this.imageIoFormat = imageIoFormat;
        this.signature = HexFormat.of().parseHex(signatureHex);
    }

    /**
     * Returns the type {@code content} starts with, comparing at most a few bytes per type.
     *
     * @param content the file's bytes
     * @return the type, or empty when it is none of them
     */
    public static Optional<ImageType> detect(byte[] content) {
        return Arrays.stream(values())
                .filter(type -> type.startsOf(content))
                .findFirst();
    }

    /**
     * Returns the type's media type.
     *
     * @return the content type, e.g. {@code image/png}
     */
    public String contentType() {
        return contentType;
    }

    /**
     * Returns the ImageIO format name that reads the type.
     *
     * @return the format name, e.g. {@code png}
     */
    public String imageIoFormat() {
        return imageIoFormat;
    }

    /**
     * Checks whether {@code content} starts with this type's signature.
     *
     * @param content the file's bytes
     * @return whether it does
     */
    private boolean startsOf(byte[] content) {
        return content.length >= signature.length
                && Arrays.equals(content, 0, signature.length, signature, 0, signature.length);
    }
}
