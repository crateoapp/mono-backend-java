package com.crateo.platform.contracts.error;

import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;

import java.io.Serial;

/**
 * Thrown by a port adapter when the called module cannot answer (timeout, unavailable). Callers of a
 * cross-module port must handle it and have a recovery path, e.g. the invoice saga's recovery job.
 * Always reported as {@code COMMON_MODULE_UNAVAILABLE}.
 */
public class ModuleCallException extends CrateoException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception with a client-visible {@code detail} and the original {@code cause}.
     *
     * @param detail the human-readable detail
     * @param cause  the original exception, or {@code null} when there is none
     */
    public ModuleCallException(@NotBlank String detail, @Nullable Throwable cause) {
        super(CommonErrorCode.MODULE_UNAVAILABLE, detail, cause);
    }
}
