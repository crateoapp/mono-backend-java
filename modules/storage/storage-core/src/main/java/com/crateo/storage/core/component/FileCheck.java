package com.crateo.storage.core.component;

import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.storage.api.enums.FilePurpose;
import com.crateo.storage.core.enums.FileVisibility;
import com.crateo.storage.core.model.CheckedFile;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Decides whether a file is acceptable for one {@code FilePurpose}; there is exactly one bean per purpose.
 */
@Validated
public interface FileCheck {

    /**
     * Returns the purpose this check is for.
     *
     * @return the purpose
     */
    FilePurpose purpose();

    /**
     * Returns who can read the purpose's files.
     *
     * @return the visibility
     */
    FileVisibility visibility();

    /**
     * Checks {@code content} and reads its type from its bytes.
     *
     * @param content the file's bytes
     * @return the accepted file's type and visibility
     * @throws CrateoException with {@code STORAGE_FILE_TOO_LARGE}, {@code STORAGE_FILE_TYPE_NOT_ALLOWED} or
     *                         {@code STORAGE_FILE_INVALID} when the purpose refuses the file
     */
    CheckedFile check(@NotNull byte[] content);
}
