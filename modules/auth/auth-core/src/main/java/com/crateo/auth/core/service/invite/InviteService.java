package com.crateo.auth.core.service.invite;

import com.crateo.auth.core.model.invite.InviteRevocation;
import com.crateo.auth.core.model.invite.NewInvite;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

/**
 * Invites people to join a business with roles at its locations, and withdraws invites; every outcome is audited.
 */
@Validated
public interface InviteService {

    /**
     * Checks the roles, the invite limit, the locations and that the email isn't already a member's, then writes the
     * invite (replacing a pending one to the same email) and sends its link after commit. Call it in the invite's
     * business scope.
     *
     * @param newInvite the email, roles, inviter, business and client IP
     * @return the new invite's ID
     * @throws ConstraintViolationException when {@code newInvite} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED}, {@code COMMON_RATE_LIMITED},
     *                                      {@code AUTH_ALREADY_MEMBER} or {@code AUTH_MEMBER_DEACTIVATED}
     */
    UUID invite(@NotNull @Valid NewInvite newInvite);

    /**
     * Marks the business's pending invite {@code REVOKED}, so its link is refused.
     *
     * @param revocation the invite, and the user, business and client IP withdrawing it
     * @throws ConstraintViolationException when {@code revocation} is null or invalid
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when no pending invite of the business matches
     */
    void revoke(@NotNull @Valid InviteRevocation revocation);
}
