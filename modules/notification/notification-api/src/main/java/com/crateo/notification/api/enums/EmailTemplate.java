package com.crateo.notification.api.enums;

import static com.crateo.notification.api.NotificationApiConstants.PARAM_BUSINESS_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_FIRST_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_INVITER_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_INVITE_URL;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_RESET_URL;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_SIGN_IN_URL;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_VERIFICATION_URL;

import java.util.Set;

/**
 * The emails NotificationModule can send. NotificationModule owns each one's subject and body; the caller supplies
 * only the parameters it names.
 */
public enum EmailTemplate {

    /** Asks a new user to verify their email address before their first sign-in. */
    EMAIL_VERIFICATION(Set.of(PARAM_FIRST_NAME, PARAM_VERIFICATION_URL)),

    /**
     * Tells a user someone tried to sign up with their email, which already has an account not yet verified, and asks
     * them to verify it so they can sign in.
     */
    EMAIL_VERIFICATION_ACCOUNT_EXISTS(Set.of(PARAM_FIRST_NAME, PARAM_VERIFICATION_URL)),

    /** Tells a verified user someone tried to sign up with their email, or asked to verify it, and links to sign-in. */
    ACCOUNT_EXISTS(Set.of(PARAM_FIRST_NAME, PARAM_SIGN_IN_URL)),

    /** Sends a user who asked to reset their password a short-lived link to set a new one. */
    PASSWORD_RESET(Set.of(PARAM_FIRST_NAME, PARAM_RESET_URL)),

    /** Invites someone to join a business, naming who invited them, with a link to accept. */
    INVITE(Set.of(PARAM_INVITER_NAME, PARAM_BUSINESS_NAME, PARAM_INVITE_URL));

    private final Set<String> requiredParams;

    /**
     * Creates a template.
     *
     * @param requiredParams the parameters every email of this template must carry
     */
    EmailTemplate(Set<String> requiredParams) {
        this.requiredParams = requiredParams;
    }

    /**
     * Returns the parameters every email of this template must carry, each non-blank.
     *
     * @return the parameter names, unmodifiable
     */
    public Set<String> requiredParams() {
        return requiredParams;
    }
}
