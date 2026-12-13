package com.crateo.auth.core.service.security;

import com.crateo.auth.core.model.security.AuditEntry;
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
     * Records {@code entry} in its own transaction. Inside a transaction it is written only after commit; otherwise
     * an {@code async} entry is written in the background. A failed write is logged, never thrown.
     *
     * @param entry what happened
     * @throws ConstraintViolationException when {@code entry} is null or invalid
     */
    void audit(@NotNull @Valid AuditEntry entry);
}
