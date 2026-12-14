package com.crateo.customer.core.service;

import com.crateo.customer.core.model.BusinessLogoEdit;
import com.crateo.customer.core.model.StoredBusinessSettings;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.validation.annotation.Validated;

/**
 * Uploads, removes and links a business's logo, kept in StorageModule. Runs outside any transaction, since it calls
 * {@code StorageApi}; the caller must already run in the business's {@code TenantContext}.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface BusinessLogoService {

    /**
     * Stores {@code content} as the logo of business {@code edit.businessId()} and points the business at it, if it is
     * still at {@code edit.version()}; then deletes the old logo. If the business changed meanwhile, the new file is
     * deleted again.
     *
     * @param edit    the business, the version read and the user
     * @param content the image's bytes
     * @return the settings at their new version, with the new logo
     * @throws ConstraintViolationException when {@code edit} or {@code content} is null, or {@code edit} is invalid
     * @throws CrateoException              with {@code COMMON_CONFLICT} when the business changed since
     *                                      {@code edit.version()}; with {@code COMMON_NOT_FOUND} when it does not
     *                                      exist; with {@code STORAGE_FILE_TOO_LARGE},
     *                                      {@code STORAGE_FILE_TYPE_NOT_ALLOWED} or {@code STORAGE_FILE_INVALID}
     *                                      when StorageModule refuses the image
     */
    @NonNull
    StoredBusinessSettings replaceLogo(@NotNull @Valid BusinessLogoEdit edit, @NotNull byte[] content);

    /**
     * Removes the logo of business {@code edit.businessId()}, if it is still at {@code edit.version()}, then deletes
     * the file. A business without a logo is returned as it is.
     *
     * @param edit the business, the version read and the user
     * @return the settings, at their new version if a logo was removed
     * @throws ConstraintViolationException when {@code edit} is null or invalid
     * @throws CrateoException              with {@code COMMON_CONFLICT} when the business changed since
     *                                      {@code edit.version()}; with {@code COMMON_NOT_FOUND} when it does not
     *                                      exist
     */
    @NonNull
    StoredBusinessSettings removeLogo(@NotNull @Valid BusinessLogoEdit edit);

    /**
     * Returns the permanent public link to the logo of {@code stored}, without reading any database.
     *
     * @param stored the business's settings
     * @return the link, or {@code null} when the business has no logo
     * @throws ConstraintViolationException when {@code stored} is null
     */
    @Nullable
    String logoUrl(@NotNull StoredBusinessSettings stored);
}
