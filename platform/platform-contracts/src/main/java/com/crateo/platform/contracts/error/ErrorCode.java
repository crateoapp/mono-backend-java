package com.crateo.platform.contracts.error;

import static com.crateo.platform.contracts.error.ErrorConstants.ERROR_CODE_SEPARATOR;

/**
 * A stable, client-visible error code. Each module's {@code -api} declares an enum implementing this
 * interface; the web layer turns it into an RFC 9457 {@code ProblemDetail}.
 */
public interface ErrorCode {

    /**
     * Returns the upper-case module prefix, e.g. {@code INVENTORY} or {@code COMMON}.
     *
     * @return the module prefix
     */
    String module();

    /**
     * Returns the error name within the module, e.g. {@code INSUFFICIENT_STOCK}. Enums implement it
     * through {@code Enum.name()}.
     *
     * @return the error name
     */
    String name();

    /**
     * Returns the HTTP status to report, as a plain {@code int} so this type stays framework-free.
     *
     * @return the HTTP status code
     */
    int httpStatus();

    /**
     * Returns the full stable code: {@code module()}, {@code _}, then {@code name()}, e.g.
     * {@code INVENTORY_INSUFFICIENT_STOCK}. Clients may rely on it, so it must never change once released.
     *
     * @return the full error code
     */
    default String code() {
        return module() + ERROR_CODE_SEPARATOR + name();
    }
}
