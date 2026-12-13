package com.crateo.auth.core.constant.invite;

/**
 * Constants for invites: the tables and columns, and the messages. The role rules are in {@code RoleConstants}, the
 * per-business limit's settings in {@code RateLimitConstants}.
 */
public final class InviteConstants {

    /* ---------- Tables and columns ---------- */
    public static final String TABLE_INVITATION = "invitation";
    public static final String TABLE_INVITATION_ROLE = "invitation_role";
    public static final String COLUMN_INVITED_BY = "invited_by";
    public static final String COLUMN_INVITATION_ID = "invitation_id";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_INVITED_BY = "invitedBy";
    public static final String FIELD_INVITATION_ID = "invitationId";
    public static final String FIELD_REVOKED_BY = "revokedBy";
    public static final String FIELD_INVITE = "invite";

    /* ---------- Messages ---------- */
    /** The email already belongs to an active member of the business. */
    public static final String DETAIL_ALREADY_MEMBER = "This person is already a member of the business";
    /** The email belongs to a deactivated member of the business. */
    public static final String DETAIL_MEMBER_DEACTIVATED = "This person was deactivated; reactivate them instead";
    /** The invite to accept was already accepted, revoked or replaced. */
    public static final String DETAIL_INVITE_NOT_PENDING = "This invite was already accepted, revoked or replaced";
    /** The invite to revoke is unknown, another business's or no longer pending. */
    public static final String DETAIL_NO_PENDING_INVITE = "No pending invite found";
    /** A new or unverified account's name or password is missing; names the field. */
    public static final String DETAIL_ACCOUNT_FIELD_REQUIRED = "%s is needed to create your account";

    /* ---------- Log-safe text ---------- */
    /** {@code InviteRow.toString}: the email masked, the inviter's names left out. */
    public static final String INVITE_ROW_TO_STRING_FORMAT =
            "InviteRow[inviteId=%s, email=%s, status=%s, invitedBy=%s, sentAt=%s]";
    /** {@code InviteSummaryRes.toString}: the email masked, the inviter's names left out. */
    public static final String INVITE_SUMMARY_RESPONSE_TO_STRING_FORMAT =
            "InviteSummaryRes[inviteId=%s, email=%s, status=%s, invitedBy=%s, sentAt=%s, roles=%s]";
    /** {@code InviterRes.toString}: the names left out. */
    public static final String INVITER_RESPONSE_TO_STRING_FORMAT = "InviterRes[userId=%s]";
    /** {@code InviteReq.toString}: the email masked. */
    public static final String INVITE_REQUEST_TO_STRING_FORMAT = "InviteReq[email=%s, roles=%s]";
    /** {@code NewInvite.toString}: the email masked, the client IP left out. */
    public static final String NEW_INVITE_TO_STRING_FORMAT =
            "NewInvite[email=%s, roles=%s, invitedBy=%s, businessId=%s]";
    /** {@code PendingInvite.toString}: the email masked. */
    public static final String PENDING_INVITE_TO_STRING_FORMAT = "PendingInvite[inviteId=%s, businessId=%s, email=%s]";
    /** {@code InviteInspection.toString}: the email masked, the business name left out. */
    public static final String INVITE_INSPECTION_TO_STRING_FORMAT =
            "InviteInspection[expiresAt=%s, email=%s, accountExists=%s]";
    /** {@code InviteInspectionRes.toString}: the email masked, the business name left out. */
    public static final String INVITE_INSPECTION_RESPONSE_TO_STRING_FORMAT =
            "InviteInspectionRes[valid=%s, expiresAt=%s, email=%s, accountExists=%s]";
    /** {@code InviteRevocation.toString}: the client IP left out. */
    public static final String INVITE_REVOCATION_TO_STRING_FORMAT =
            "InviteRevocation[inviteId=%s, revokedBy=%s, businessId=%s]";
    /** {@code InviteAcceptance.toString}: the client IP left out. */
    public static final String INVITE_ACCEPTANCE_TO_STRING_FORMAT =
            "InviteAcceptance[invite=%s, user=%s, accountSetup=%s]";
    /** {@code AccountSetup.toString}: the masked identity, never the password hash. */
    public static final String ACCOUNT_SETUP_TO_STRING_FORMAT = "AccountSetup[identity=%s, passwordHash=****]";
    /** {@code InspectInviteReq.toString}: never the token. */
    public static final String INSPECT_INVITE_REQUEST_TO_STRING = "InspectInviteReq[token=****]";
    /** {@code AcceptInviteReq.toString}: never the token, the names or the password. */
    public static final String ACCEPT_INVITE_REQUEST_TO_STRING = "AcceptInviteReq[token=****, password=****]";

    /**
     * Not instantiable.
     */
    private InviteConstants() {
    }
}
