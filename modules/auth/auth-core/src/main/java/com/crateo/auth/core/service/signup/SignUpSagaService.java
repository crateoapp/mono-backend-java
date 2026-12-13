package com.crateo.auth.core.service.signup;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.validation.annotation.Validated;

/**
 * Runs a sign-up's saga (design doc §7): CustomerModule creates the business, InventoryModule its default location,
 * this module the Owner membership, and VerificationModule emails the verification link. No transaction spans two
 * modules. Each step is idempotent, keyed by the sign-up's ID, and the sign-up's status records the last step done,
 * so a later run starts where an earlier one stopped and a repeated step returns its first result.
 *
 * <p>Called by {@code SignUpOpenedListener} once a sign-up commits, and by {@code SignUpRecoveryJob} for every due
 * sign-up. A run first claims the sign-up, so two runs never work on it at once; a claim lasts
 * {@code crateo.auth.sign-up-saga.lease}, after which a stopped run's sign-up is due again.
 *
 * <p>{@code @Validated}: the constraint below is checked on every call through the Spring proxy.
 */
@Validated
public interface SignUpSagaService {

    /**
     * Claims {@code signUpId} when it is open and due, then runs its steps from its status to {@code COMPLETED}. When a
     * step fails, the sign-up is due again after the wait {@code retry-delays} gives this attempt; when the last
     * attempt fails, it is marked {@code FAILED} and logged as an error. Returns quietly when the sign-up is not due:
     * already done, held by another run, or waiting for its next attempt. Call it with no {@code TenantContext} scope
     * and outside any transaction: each step sets its own scope, and the other modules' calls must not join one.
     *
     * @param signUpId the sign-up
     * @throws ConstraintViolationException when {@code signUpId} is null
     * @throws DataAccessException          when the sign-up can't be claimed, read, or its failure recorded; it stays
     *                                      due for a later run
     */
    void resume(@NotNull UUID signUpId);
}
