package com.crateo.auth.core.service.signup;

import com.crateo.auth.core.entity.SignUp;
import com.crateo.auth.core.enums.SignUpStatus;
import com.crateo.auth.core.model.signup.NewSignUp;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.validation.annotation.Validated;

/**
 * The sign-up saga's own writes in {@code crateo_auth}, each one short transaction: the user and the sign-up at the
 * start, the Owner membership, and each step's progress ({@code advance}), which both {@code createOwner} and the
 * saga's other steps record through the same conditional update.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface SignUpRecordService {

    /**
     * Writes {@code newSignUp}'s user, with the email unverified, and its sign-up, due at once, in one transaction,
     * and publishes {@code SignUpOpenedEvent} in it; the IDs of the user, the sign-up and the future business are new
     * UUIDv7s. When the email already has an account, writes nothing. Call it in the system scope.
     *
     * @param newSignUp the business name, identity and password hash
     * @return the new user's ID, or empty when the email already has an account
     * @throws ConstraintViolationException    when {@code newSignUp} is null or invalid
     * @throws DataIntegrityViolationException when a sign-up running at the same moment took the email first
     */
    Optional<UUID> open(@NotNull @Valid NewSignUp newSignUp);

    /**
     * Creates {@code signUp}'s Owner membership, with the {@code OWNER} role at every location, and moves the
     * sign-up from {@code LOCATION_CREATED} to {@code MEMBERSHIP_CREATED}, in one transaction. The move is conditional
     * on the run that claimed the sign-up still holding it, so a membership is only ever written once. Call it in the
     * scope of the sign-up's business, and drop the user's cached access after it returns.
     *
     * @param signUp the claimed sign-up, as its run read it
     * @return {@code MEMBERSHIP_CREATED}
     * @throws ConstraintViolationException when {@code signUp} is null
     * @throws IllegalStateException        when the run's claim was lost: another run moved the sign-up on, or claimed
     *                                      it after the lease ran out; nothing is written
     */
    SignUpStatus createOwner(@NotNull SignUp signUp);

    /**
     * Records that {@code signUp}'s run finished the step from {@code from} to {@code to}: moves the sign-up to
     * {@code to}, on condition that it is still at {@code from} with the run's attempt, so a run whose claim was lost
     * can never move it on. Joins the caller's transaction when there is one, otherwise runs in its own. Call it in a
     * {@code TenantContext} scope: {@code sign_up} has no tenant, so any scope reads it.
     *
     * @param signUp the claimed sign-up, as its run read it
     * @param from   the status the step started from
     * @param to     the status the step reached
     * @return {@code to}
     * @throws ConstraintViolationException when an argument is null
     * @throws IllegalStateException        when the run's claim was lost: another run moved the sign-up on, or claimed
     *                                      it after the lease ran out
     */
    SignUpStatus advance(@NotNull SignUp signUp, @NotNull SignUpStatus from, @NotNull SignUpStatus to);
}
