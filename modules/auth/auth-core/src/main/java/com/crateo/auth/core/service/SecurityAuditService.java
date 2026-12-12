package com.crateo.auth.core.service;

import com.crateo.auth.core.model.AuditEntry;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Records security events in {@code security_audit_event} (design doc §8: sign-ins, failures, lockouts). Callers run
 * it in {@code TenantContext.runAsSystem}, since most events happen before any tenant is known.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface SecurityAuditService {

    /**
     * Records {@code entry} in its own short transaction, or in the caller's when there is one. A failed write is
     * logged at error, not thrown, so it never fails the request it describes.
     *
     * @param entry what happened
     * @throws ConstraintViolationException when {@code entry} is null or invalid
     */
    void audit(@NotNull @Valid AuditEntry entry);
}
