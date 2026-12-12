package com.crateo.notification.api;

/**
 * Constants of NotificationModule's public contract: the limits on an email's template parameters, the parameter
 * names each {@code EmailTemplate} needs, and field names.
 */
public final class NotificationApiConstants {

    /* ---------- Email template parameters ---------- */
    /** Most parameters one email may carry. */
    public static final int MAX_EMAIL_PARAMS = 20;
    /** Longest parameter name. */
    public static final int MAX_EMAIL_PARAM_NAME_LENGTH = 64;
    /** Longest parameter value, e.g. a verification link with its token. */
    public static final int MAX_EMAIL_PARAM_VALUE_LENGTH = 2048;
    /** The recipient's first name, used in the greeting. */
    public static final String PARAM_FIRST_NAME = "firstName";
    /** The absolute link that verifies the recipient's email address. */
    public static final String PARAM_VERIFICATION_URL = "verificationUrl";
    /** The absolute link to the web app's sign-in page. */
    public static final String PARAM_SIGN_IN_URL = "signInUrl";
    /** The absolute link that lets the recipient set a new password. */
    public static final String PARAM_RESET_URL = "resetUrl";
    /** The first name of the user who sent an invite. */
    public static final String PARAM_INVITER_NAME = "inviterName";
    /** The name of the business the recipient is invited to. */
    public static final String PARAM_BUSINESS_NAME = "businessName";
    /** The absolute link that lets the recipient accept an invite. */
    public static final String PARAM_INVITE_URL = "inviteUrl";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_TEMPLATE = "template";
    public static final String FIELD_RECIPIENT = "recipient";
    public static final String FIELD_PARAMS = "params";
    public static final String FIELD_DELIVERY_ID = "deliveryId";

    /* ---------- Masking ---------- */
    /** {@code SendEmailCommand.toString}: the key and template only, never the recipient or the parameters. */
    public static final String SEND_EMAIL_COMMAND_TO_STRING_FORMAT = "SendEmailCommand[idempotencyKey=%s, template=%s]";

    /**
     * Not instantiable.
     */
    private NotificationApiConstants() {
    }
}
