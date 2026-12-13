package com.crateo.auth.core.dto.response.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.INVITE_INSPECTION_RESPONSE_TO_STRING_FORMAT;

import com.crateo.auth.core.model.invite.InviteInspection;
import com.crateo.auth.core.util.Emails;
import java.time.Instant;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code POST /invites/inspect}. The other fields are set only when {@code valid}.
 *
 * @param valid         whether the link can be used to accept the invite now
 * @param expiresAt     when the link stops working
 * @param businessName  the business the invitee is asked to join
 * @param email         the invited address
 * @param accountExists whether the address has a verified account
 */
public record InviteInspectionRes(
        boolean valid,
        @Nullable Instant expiresAt,
        @Nullable String businessName,
        @Nullable String email,
        @Nullable Boolean accountExists
) {

    /**
     * Returns the answer for a usable link.
     *
     * @param inspection the pending invite's details
     * @return a valid answer
     */
    public static @NonNull InviteInspectionRes valid(@NonNull InviteInspection inspection) {
        return new InviteInspectionRes(true, inspection.expiresAt(), inspection.businessName(), inspection.email(),
                inspection.accountExists());
    }

    /**
     * Returns the answer for a link that can't be used.
     *
     * @return an invalid answer, with every other field {@code null}
     */
    public static @NonNull InviteInspectionRes invalid() {
        return new InviteInspectionRes(false, null, null, null, null);
    }

    /**
     * Describes the answer with the email masked by {@code Emails.mask}, and without the business name.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(INVITE_INSPECTION_RESPONSE_TO_STRING_FORMAT, valid, expiresAt, Emails.mask(email),
                accountExists);
    }
}
