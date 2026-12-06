package com.crateo.platform.contracts.error;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

import java.io.Serial;

/**
 * Base runtime exception carrying a stable {@link ErrorCode}. The web layer maps it to a
 * {@code ProblemDetail} using {@code ErrorCode.httpStatus()} and {@code ErrorCode.code()}.
 * The detail message is client-visible, so it must never contain secrets or personal data.
 */
public class CrateoException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient ErrorCode errorCode;

    /**
     * Creates an exception with {@code errorCode} and a client-visible {@code detail}.
     *
     * @param errorCode the stable error code
     * @param detail    the human-readable detail
     */
    public CrateoException(@NotNull ErrorCode errorCode, @NotBlank String detail) {
        this(errorCode, detail, null);
    }

    /**
     * Creates an exception with {@code errorCode}, a client-visible {@code detail} and the original
     * {@code cause}, which is preserved for logs and never shown to clients.
     *
     * @param errorCode the stable error code
     * @param detail    the human-readable detail
     * @param cause     the original exception, or {@code null} when there is none
     */
    public CrateoException(@NotNull ErrorCode errorCode, @NotBlank String detail, @Nullable Throwable cause) {
        super(detail, cause);
        this.errorCode = errorCode;
    }

    /**
     * Returns the stable error code.
     *
     * @return the {@link ErrorCode} of this exception
     */
    public ErrorCode errorCode() {
        return errorCode;
    }
}
