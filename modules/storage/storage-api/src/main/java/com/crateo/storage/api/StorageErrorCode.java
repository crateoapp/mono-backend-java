package com.crateo.storage.api;

import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_CONTENT_TOO_LARGE;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_UNPROCESSABLE_CONTENT;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_UNSUPPORTED_MEDIA_TYPE;
import static com.crateo.storage.api.StorageApiConstants.STORAGE_ERROR_MODULE;

import com.crateo.platform.contracts.error.ErrorCode;
import org.jspecify.annotations.NonNull;

/**
 * StorageModule's error codes, reported as {@code STORAGE_<NAME>}.
 */
public enum StorageErrorCode implements ErrorCode {

    /** The file is larger than its purpose allows. */
    FILE_TOO_LARGE(HTTP_CONTENT_TOO_LARGE),
    /** The file's real type, read from its bytes, is not one its purpose allows. */
    FILE_TYPE_NOT_ALLOWED(HTTP_UNSUPPORTED_MEDIA_TYPE),
    /** The file has an allowed type but is damaged or outside its purpose's bounds, e.g. an image too small. */
    FILE_INVALID(HTTP_UNPROCESSABLE_CONTENT);

    private final int httpStatus;

    /**
     * Creates a storage error code bound to {@code httpStatus}.
     *
     * @param httpStatus the HTTP status reported for this code
     */
    StorageErrorCode(int httpStatus) {
        this.httpStatus = httpStatus;
    }

    @NonNull
    @Override
    public String module() {
        return STORAGE_ERROR_MODULE;
    }

    @Override
    public int httpStatus() {
        return httpStatus;
    }
}
