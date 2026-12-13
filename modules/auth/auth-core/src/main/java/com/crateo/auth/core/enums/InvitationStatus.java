package com.crateo.auth.core.enums;

/**
 * Where an invite stands.
 */
public enum InvitationStatus {

    /** Sent and not yet accepted; its link works until it expires. */
    PENDING,

    /** Accepted: the invitee is now a member. */
    ACCEPTED,

    /** A newer invite to the same email replaced it; its link is refused. */
    REPLACED,

    /** The business withdrew it; its link is refused. */
    REVOKED
}
