package com.crateo.platform.contracts.response;

import static com.crateo.platform.contracts.response.ResponseConstants.FIELD_DATA;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;

/**
 * The success body of every API route that returns one resource: {@code {"data": ...}}. A cursor-paged list uses
 * {@code ApiPage} instead, a {@code 204} has no body, and every failure is an RFC 9457 {@code ProblemDetail}; the
 * HTTP status and content type tell them apart, so there is no success flag. Keeping {@code data} under its own key
 * lets later fields be added without breaking clients. The only route that does not use it is the JWKS endpoint,
 * whose shape RFC 7517 fixes.
 *
 * <p>Named {@code ApiResult}, not {@code ApiResponse}, so it never clashes with the OpenAPI annotation of that name.
 *
 * @param data the resource
 * @param <T>  the resource type
 */
public record ApiResult<T>(@NotNull T data) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code data} is null
     */
    public ApiResult {
        Guards.requireNonNull(data, FIELD_DATA);
    }

    /**
     * Wraps {@code data}.
     *
     * @param data the resource
     * @param <T>  the resource type
     * @return the body
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code data} is null
     */
    public static <T> ApiResult<T> of(@NotNull T data) {
        return new ApiResult<>(data);
    }
}
