package com.crateo.storage.core.util;

import static com.crateo.storage.core.constant.FileConstants.OBJECT_KEY_FORMAT;

import com.crateo.storage.core.enums.FileVisibility;
import java.util.UUID;

/**
 * Builds S3 object keys.
 */
public final class ObjectKeys {

    /**
     * Not instantiable.
     */
    private ObjectKeys() {
    }

    /**
     * Returns the key of file {@code fileId} of business {@code businessId}:
     * {@code <visibility prefix>/<businessId>/<fileId>}, e.g. {@code public/<businessId>/<fileId>}.
     *
     * @param visibility the file's visibility
     * @param businessId the business
     * @param fileId     the file
     * @return the object key
     */
    public static String of(FileVisibility visibility, UUID businessId, UUID fileId) {
        return String.format(OBJECT_KEY_FORMAT, visibility.keyPrefix(), businessId, fileId);
    }
}
