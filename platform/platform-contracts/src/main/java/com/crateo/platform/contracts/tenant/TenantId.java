package com.crateo.platform.contracts.tenant;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.MSG_INVALID_UUID;
import static com.crateo.platform.contracts.Constants.SYSTEM_TENANT_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * The tenant, i.e. the business that owns the data ({@code business_id} in every tenant table).
 *
 * @param value the business ID
 */
public record TenantId(@NotNull UUID value) {

    /**
     * Validates the record: {@code value} must not be null.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code value} is null
     */
    public TenantId {
        Guards.requireNonNull(value, FIELD_BUSINESS_ID);
    }

    /**
     * Wraps a business ID.
     *
     * @param value the business ID
     * @return the {@code TenantId}
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code value} is null
     */
    public static TenantId of(@NotNull UUID value) {
        return new TenantId(value);
    }

    /**
     * Returns the system (root) tenant, {@code SYSTEM_TENANT_ID}, which a system scope stands for wherever a tenant is
     * needed. Never a real business.
     *
     * @return the system {@code TenantId}
     */
    public static TenantId system() {
        return TenantId.of(SYSTEM_TENANT_ID);
    }

    /**
     * Parses a business ID from its canonical string form, e.g. a JWT {@code bid} claim.
     *
     * @param value the UUID string
     * @return the {@code TenantId}
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code value} is blank or not a
     *                         UUID, keeping the parse error as the cause
     */
    public static TenantId parse(@NotBlank String value) {
        Guards.requireNotBlank(value, FIELD_BUSINESS_ID);
        try {
            return new TenantId(UUID.fromString(value.trim()));
        } catch (IllegalArgumentException e) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED,
                    String.format(MSG_INVALID_UUID, FIELD_BUSINESS_ID), e);
        }
    }

    /**
     * Returns the canonical UUID string, so logs and messages show the bare ID.
     *
     * @return {@code value} as a string
     */
    @Override
    public String toString() {
        return value.toString();
    }
}
