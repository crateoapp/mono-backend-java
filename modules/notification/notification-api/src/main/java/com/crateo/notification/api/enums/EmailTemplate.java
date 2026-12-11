package com.crateo.notification.api.enums;

import static com.crateo.notification.api.NotificationApiConstants.PARAM_FIRST_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_VERIFICATION_URL;

import java.util.Set;

/**
 * The emails NotificationModule can send. NotificationModule owns each one's subject and body; the caller supplies
 * only the parameters it names.
 */
public enum EmailTemplate {

    /** Asks a new user to verify their email address before their first sign-in. */
    EMAIL_VERIFICATION(Set.of(PARAM_FIRST_NAME, PARAM_VERIFICATION_URL));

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
