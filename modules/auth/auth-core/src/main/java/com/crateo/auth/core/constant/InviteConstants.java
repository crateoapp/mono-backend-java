package com.crateo.auth.core.constant;

import com.crateo.platform.contracts.security.Role;
import java.util.Set;

/**
 * Constants for invites: the tables and columns, the role rules, and the messages. The per-business limit's settings
 * are in {@code RateLimitConstants}.
 */
public final class InviteConstants {

    /* ---------- Tables and columns ---------- */
    public static final String TABLE_INVITATION = "invitation";
    public static final String TABLE_INVITATION_ROLE = "invitation_role";
    public static final String COLUMN_INVITED_BY = "invited_by";
    public static final String COLUMN_INVITATION_ID = "invitation_id";

    /* ---------- Role rules ---------- */
    /** Fewest role entries one invite may hold. */
    public static final int MIN_INVITE_ROLES = 1;
    /** Most role entries one invite may hold, so one invite gives roles at no more than 10 locations. */
    public static final int MAX_INVITE_ROLES = 10;
    /** Roles that apply at every location: an invite giving one holds only that entry, with no location. */
    public static final Set<Role> BUSINESS_WIDE_ROLES = Set.of(Role.OWNER, Role.ACCOUNTANT);

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_ROLES = "roles";
    public static final String FIELD_INVITED_BY = "invitedBy";
    public static final String FIELD_INVITATION_ID = "invitationId";
    public static final String FIELD_REVOKED_BY = "revokedBy";
    public static final String FIELD_INVITE = "invite";

    /* ---------- Messages ---------- */
    /** An {@code OWNER} or {@code ACCOUNTANT} entry came with a location or with other entries. */
    public static final String DETAIL_BUSINESS_WIDE_ROLE_ALONE =
            "%s applies at every location: it must be the invite's only role, with no locationId";
    /** A location-scoped role came without a location. */
    public static final String DETAIL_LOCATION_REQUIRED = "%s needs a locationId";
    /** Two entries named the same location. */
    public static final String DETAIL_DUPLICATE_LOCATION = "A location may appear only once in an invite";
    /** A location is unknown, inactive or another business's; the detail never says which. */
    public static final String DETAIL_UNKNOWN_LOCATIONS = "One or more locations were not found";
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
