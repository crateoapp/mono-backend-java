package com.crateo.storage.core.enums;

import static com.crateo.storage.core.constant.FileConstants.KEY_PREFIX_PRIVATE;
import static com.crateo.storage.core.constant.FileConstants.KEY_PREFIX_PUBLIC;

/**
 * Who can read a purpose's files, and so the bucket prefix they live under. The bucket policy allows anonymous reads
 * of the {@code public/} prefix only.
 */
public enum FileVisibility {

    /** Anyone with the permanent link, e.g. logos shown on invoices. */
    PUBLIC(KEY_PREFIX_PUBLIC),
    /** Only holders of a signed, expiring link. */
    PRIVATE(KEY_PREFIX_PRIVATE);

    private final String keyPrefix;

    /**
     * Creates the visibility.
     *
     * @param keyPrefix the first segment of its objects' keys
     */
    FileVisibility(String keyPrefix) {
        this.keyPrefix = keyPrefix;
    }

    /**
     * Returns the first segment of its objects' keys.
     *
     * @return the key prefix
     */
    public String keyPrefix() {
        return keyPrefix;
    }
}
