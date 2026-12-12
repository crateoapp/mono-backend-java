package com.crateo.notification.core.component;

import static com.crateo.notification.core.constant.EmailConstants.HTML_TEMPLATE_SUFFIX;
import static com.crateo.notification.core.constant.EmailConstants.SUBJECT_ACCOUNT_EXISTS;
import static com.crateo.notification.core.constant.EmailConstants.SUBJECT_EMAIL_VERIFICATION;
import static com.crateo.notification.core.constant.EmailConstants.SUBJECT_EMAIL_VERIFICATION_ACCOUNT_EXISTS;
import static com.crateo.notification.core.constant.EmailConstants.SUBJECT_INVITE;
import static com.crateo.notification.core.constant.EmailConstants.SUBJECT_PASSWORD_RESET;
import static com.crateo.notification.core.constant.EmailConstants.TEMPLATE_ACCOUNT_EXISTS;
import static com.crateo.notification.core.constant.EmailConstants.TEMPLATE_EMAIL_VERIFICATION;
import static com.crateo.notification.core.constant.EmailConstants.TEMPLATE_EMAIL_VERIFICATION_ACCOUNT_EXISTS;
import static com.crateo.notification.core.constant.EmailConstants.TEMPLATE_INVITE;
import static com.crateo.notification.core.constant.EmailConstants.TEMPLATE_PASSWORD_RESET;
import static com.crateo.notification.core.constant.EmailConstants.TEXT_TEMPLATE_SUFFIX;

import com.crateo.notification.api.enums.EmailTemplate;
import com.crateo.notification.core.model.RenderedEmail;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotNull;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.exceptions.TemplateEngineException;

/**
 * Renders an {@code EmailTemplate} with Thymeleaf into a subject and HTML and plain-text bodies. Each template is a
 * pair of classpath files, {@code templates/email/<name>.html} and {@code <name>.txt}; the subject is a constant.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Component
@Validated
public class EmailRenderer {

    private final ITemplateEngine templateEngine;

    /**
     * Creates the renderer.
     *
     * @param templateEngine the notification module's Thymeleaf engine
     */
    public EmailRenderer(ITemplateEngine templateEngine) {
        this.templateEngine = templateEngine;
    }

    /**
     * Renders {@code template} with {@code params}, in English. Values are escaped in the HTML body; the switch is
     * exhaustive, so a new {@code EmailTemplate} does not compile until it is given files and a subject here.
     *
     * @param template which email
     * @param params   the template's parameters by name
     * @return the subject and both bodies
     * @throws ConstraintViolationException when an argument is null
     * @throws TemplateEngineException      when a template file is missing or does not parse
     */
    public RenderedEmail render(@NotNull EmailTemplate template, @NotNull Map<String, String> params) {
        return switch (template) {
            case EMAIL_VERIFICATION -> render(TEMPLATE_EMAIL_VERIFICATION, SUBJECT_EMAIL_VERIFICATION, params);
            case EMAIL_VERIFICATION_ACCOUNT_EXISTS -> render(TEMPLATE_EMAIL_VERIFICATION_ACCOUNT_EXISTS,
                    SUBJECT_EMAIL_VERIFICATION_ACCOUNT_EXISTS, params);
            case ACCOUNT_EXISTS -> render(TEMPLATE_ACCOUNT_EXISTS, SUBJECT_ACCOUNT_EXISTS, params);
            case PASSWORD_RESET -> render(TEMPLATE_PASSWORD_RESET, SUBJECT_PASSWORD_RESET, params);
            case INVITE -> render(TEMPLATE_INVITE, SUBJECT_INVITE, params);
        };
    }

    /**
     * Renders the {@code .html} and {@code .txt} files of template {@code name} with {@code params} as variables.
     *
     * @param name    the template's file name, without its suffix
     * @param subject the subject line
     * @param params  the template's parameters by name
     * @return the subject and both bodies
     * @throws TemplateEngineException when a template file is missing or does not parse
     */
    private RenderedEmail render(String name, String subject, Map<String, String> params) {
        Context context = new Context(Locale.ENGLISH);
        params.forEach(context::setVariable);
        String html = templateEngine.process(name + HTML_TEMPLATE_SUFFIX, context);
        String text = templateEngine.process(name + TEXT_TEMPLATE_SUFFIX, context);
        return new RenderedEmail(subject, html, text);
    }
}
