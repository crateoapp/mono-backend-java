package com.crateo.auth.core.service;

import com.crateo.auth.core.model.AccountSetup;
import com.crateo.auth.core.model.NewInvite;
import com.crateo.auth.core.model.PendingInvite;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

/**
 * Writes invites and their acceptance, each in its own short transaction.
 */
@Validated
public interface InviteRecordService {

    /**
     * Marks the business's pending invite for {@code newInvite}'s email, if any, {@code REPLACED}, then writes a new
     * pending invite and its roles, in one transaction; a role with no location is stored at
     * {@code UserConstants.ALL_LOCATIONS_ID}. Call it in the business's {@code TenantContext} scope, with roles already
     * checked by {@code InviteService}.
     *
     * @param newInvite the invite: its email, roles, inviter and business are written
     * @return the new invite's ID (UUIDv7)
     * @throws ConstraintViolationException when {@code newInvite} is null or invalid
     */
    UUID create(@NotNull @Valid NewInvite newInvite);

    /**
     * Marks {@code invite} {@code ACCEPTED} and makes the verified user {@code userId} a member with its roles. Call
     * it in the invite's business scope.
     *
     * @param invite the invite
     * @param userId the verified user with the invite's email
     * @return {@code userId}
     * @throws ConstraintViolationException when an argument is invalid
     * @throws CrateoException              with {@code AUTH_INVITE_NOT_PENDING}
     * @throws org.springframework.dao.DataIntegrityViolationException when the user is already a member
     */
    UUID acceptAsMember(@NotNull @Valid PendingInvite invite, @NotNull UUID userId);

    /**
     * Same as {@code acceptAsMember}, but first sets the unverified user's names and password from
     * {@code accountSetup} and verifies their email.
     *
     * @param userId       the unverified user with the invite's email
     * @param invite       the invite
     * @param accountSetup the names and password hash
     * @return {@code userId}
     * @throws ConstraintViolationException when an argument is invalid
     * @throws CrateoException              with {@code AUTH_INVITE_NOT_PENDING}
     * @throws org.springframework.dao.DataIntegrityViolationException when the user is already a member
     */
    UUID acceptAsUnverifiedUser(
            @NotNull UUID userId,
            @NotNull @Valid PendingInvite invite,
            @NotNull @Valid AccountSetup accountSetup
    );

    /**
     * Same as {@code acceptAsMember}, but first creates the user from {@code accountSetup}, with the email verified.
     *
     * @param invite       the invite
     * @param accountSetup the names, email and password hash
     * @return the new user's ID (UUIDv7)
     * @throws ConstraintViolationException when an argument is invalid
     * @throws CrateoException              with {@code AUTH_INVITE_NOT_PENDING}
     * @throws org.springframework.dao.DataIntegrityViolationException when the email already has an account
     */
    UUID acceptAsNewUser(@NotNull @Valid PendingInvite invite, @NotNull @Valid AccountSetup accountSetup);
}
