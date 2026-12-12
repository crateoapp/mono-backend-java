package com.crateo.auth.core.service;

import com.crateo.auth.core.model.NewInvite;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

/**
 * Writes invites. Kept apart from {@code InviteService} so the write commits in its own short transaction before the
 * link is sent.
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
}
