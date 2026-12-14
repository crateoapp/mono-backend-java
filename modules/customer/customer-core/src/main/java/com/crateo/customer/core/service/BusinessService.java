package com.crateo.customer.core.service;

import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.customer.api.dto.query.BusinessQuery;
import com.crateo.customer.api.dto.result.BusinessResult;
import com.crateo.customer.core.model.BusinessLogoEdit;
import com.crateo.customer.core.model.BusinessSettingsChange;
import com.crateo.customer.core.model.StoredBusinessSettings;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.validation.annotation.Validated;

/**
 * Creates and reads businesses, the tenants, and reads and saves their settings and logo.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface BusinessService {

    /**
     * Creates the business {@code command.businessId()} in one {@code @CustomerTransactional} transaction, once per
     * {@code command.idempotencyKey()}: the first call stores the trimmed name, the currency {@code NGN} and
     * {@code createdBy}; a repeat with the same command returns the first result and writes nothing. The caller must
     * already run in {@code TenantContext.callAs(command.businessId())}, entered before the transaction starts, since
     * the idempotency record is kept per tenant.
     *
     * @param command what to create
     * @return the created business's ID and stored name
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws CrateoException              with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was already used for
     *                                      a different command
     * @throws IllegalStateException        when no tenant scope is active
     */
    @NonNull
    BusinessResult create(@NotNull @Valid CreateBusinessCommand command);

    /**
     * Reads business {@code query.businessId()} by primary key in a read-only {@code @CustomerTransactional}
     * transaction. The caller must already run in {@code TenantContext.callAs(query.businessId())}.
     *
     * @param query the business
     * @return its ID and name
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when no such business exists
     */
    @NonNull
    BusinessResult get(@NotNull @Valid BusinessQuery query);

    /**
     * Reads the settings of business {@code businessId} in a read-only {@code @CustomerTransactional} transaction, one
     * query. The caller must already run in that business's {@code TenantContext}.
     *
     * @param businessId the business
     * @return its settings and their version
     * @throws ConstraintViolationException when {@code businessId} is null
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when no such business exists
     */
    @NonNull
    StoredBusinessSettings getSettings(@NotNull UUID businessId);

    /**
     * Saves {@code change.settings()} in one {@code @CustomerTransactional} transaction, only if the stored settings
     * are still at {@code change.version()}: the row moves to the next version with {@code change.updatedBy()}, its
     * logo is read back, and a {@code BusinessProfileChanged} event at that version goes to the outbox in the same
     * transaction. The caller must already run in that business's {@code TenantContext}.
     *
     * @param change the business, the version read, the user and the new settings
     * @return the saved settings at their new version, with the business's logo
     * @throws ConstraintViolationException when {@code change} is null or invalid
     * @throws CrateoException              with {@code COMMON_CONFLICT} when the settings changed since
     *                                      {@code change.version()}, or the business does not exist
     */
    @NonNull
    StoredBusinessSettings updateSettings(@NotNull @Valid BusinessSettingsChange change);

    /**
     * Sets the logo of business {@code edit.businessId()} to {@code logoFileId} in one {@code @CustomerTransactional}
     * transaction, only if it is still at {@code edit.version()}: the row moves to the next version with
     * {@code edit.updatedBy()}, and a {@code BusinessLogoChanged} event at that version goes to the outbox. The caller
     * must already run in that business's {@code TenantContext}.
     *
     * @param edit       the business, the version read and the user
     * @param logoFileId the stored logo file, or {@code null} to remove the logo
     * @return the business's new version
     * @throws ConstraintViolationException when {@code edit} is null or invalid
     * @throws CrateoException              with {@code COMMON_CONFLICT} when the business changed since
     *                                      {@code edit.version()}, or does not exist
     */
    long updateLogo(@NotNull @Valid BusinessLogoEdit edit, @Nullable UUID logoFileId);
}
