package com.crateo.notification.core.model;

import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.NonNull;

/**
 * An email ready to send: its subject and its HTML and plain-text bodies, sent together so every mail client can show
 * one. Built only by {@code EmailRenderer}, so its constraints are documentation.
 *
 * @param subject the subject line
 * @param html    the HTML body, with every parameter escaped
 * @param text    the plain-text body
 */
public record RenderedEmail(@NotBlank String subject, @NotBlank String html, @NotBlank String text) {

    /**
     * Returns the subject only: the bodies may hold a secret, e.g. a verification link.
     *
     * @return the subject
     */
    @NonNull
    @Override
    public String toString() {
        return subject;
    }
}
