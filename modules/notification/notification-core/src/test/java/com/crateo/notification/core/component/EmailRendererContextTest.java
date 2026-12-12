package com.crateo.notification.core.component;

import static com.crateo.notification.api.NotificationApiConstants.PARAM_BUSINESS_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_FIRST_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_INVITER_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_INVITE_URL;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_RESET_URL;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_SIGN_IN_URL;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_VERIFICATION_URL;
import static com.crateo.notification.core.NotificationTestFixtures.FIRST_NAME;
import static com.crateo.notification.core.NotificationTestFixtures.PARAMS;
import static com.crateo.notification.core.NotificationTestFixtures.TEMPLATE;
import static com.crateo.notification.core.NotificationTestFixtures.VERIFICATION_URL;
import static com.crateo.notification.core.constant.EmailConstants.SUBJECT_ACCOUNT_EXISTS;
import static com.crateo.notification.core.constant.EmailConstants.SUBJECT_EMAIL_VERIFICATION;
import static com.crateo.notification.core.constant.EmailConstants.SUBJECT_EMAIL_VERIFICATION_ACCOUNT_EXISTS;
import static com.crateo.notification.core.constant.EmailConstants.SUBJECT_INVITE;
import static com.crateo.notification.core.constant.EmailConstants.SUBJECT_PASSWORD_RESET;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.notification.api.enums.EmailTemplate;
import com.crateo.notification.core.config.NotificationConfiguration;
import com.crateo.notification.core.model.RenderedEmail;
import jakarta.validation.ConstraintViolationException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Tests {@code EmailRenderer} with the real Thymeleaf engine {@code NotificationConfiguration} builds: each template's
 * subject and both bodies, escaping in the HTML body only, and argument checks through the Spring proxy.
 */
class EmailRendererContextTest {

    private static final String HTML_FIRST_NAME = "<b>Ada</b>";
    private static final String ESCAPED_FIRST_NAME = "&lt;b&gt;Ada&lt;/b&gt;";
    private static final String HREF_FORMAT = "href=\"%s\"";
    private static final String SIGN_IN_URL = "https://app.crateo.test/sign-in";
    private static final String RESET_URL = "https://app.crateo.test/reset-password#token=secret";
    private static final String INVITE_URL = "https://app.crateo.test/accept-invite#token=secret";
    private static final String INVITER_NAME = "Grace";
    private static final String BUSINESS_NAME = "Ada Stores";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(NotificationConfiguration.class, EmailRenderer.class);

    /**
     * Verifies {@code EMAIL_VERIFICATION} renders its subject, greets the recipient by first name and links to the
     * verification URL in both bodies.
     */
    @Test
    void rendersEmailVerification() {
        runner.run(context -> {
            RenderedEmail renderedEmail = context.getBean(EmailRenderer.class).render(TEMPLATE, PARAMS);

            assertThat(renderedEmail.subject()).isEqualTo(SUBJECT_EMAIL_VERIFICATION);
            assertThat(renderedEmail.html()).contains(FIRST_NAME)
                    .contains(String.format(HREF_FORMAT, VERIFICATION_URL));
            assertThat(renderedEmail.text()).contains(FIRST_NAME, VERIFICATION_URL);
        });
    }

    /**
     * Verifies {@code EMAIL_VERIFICATION_ACCOUNT_EXISTS} renders its own subject, greets the recipient by first name
     * and links to the verification URL in both bodies.
     */
    @Test
    void rendersAccountExistsVerification() {
        runner.run(context -> {
            RenderedEmail renderedEmail = context.getBean(EmailRenderer.class)
                    .render(EmailTemplate.EMAIL_VERIFICATION_ACCOUNT_EXISTS, PARAMS);

            assertThat(renderedEmail.subject()).isEqualTo(SUBJECT_EMAIL_VERIFICATION_ACCOUNT_EXISTS);
            assertThat(renderedEmail.html()).contains(FIRST_NAME)
                    .contains(String.format(HREF_FORMAT, VERIFICATION_URL));
            assertThat(renderedEmail.text()).contains(FIRST_NAME, VERIFICATION_URL);
        });
    }

    /**
     * Verifies {@code ACCOUNT_EXISTS} renders its subject, greets the recipient by first name and links to the
     * sign-in URL in both bodies.
     */
    @Test
    void rendersAccountExists() {
        Map<String, String> params = Map.of(PARAM_FIRST_NAME, FIRST_NAME, PARAM_SIGN_IN_URL, SIGN_IN_URL);

        runner.run(context -> {
            RenderedEmail renderedEmail = context.getBean(EmailRenderer.class)
                    .render(EmailTemplate.ACCOUNT_EXISTS, params);

            assertThat(renderedEmail.subject()).isEqualTo(SUBJECT_ACCOUNT_EXISTS);
            assertThat(renderedEmail.html()).contains(FIRST_NAME).contains(String.format(HREF_FORMAT, SIGN_IN_URL));
            assertThat(renderedEmail.text()).contains(FIRST_NAME, SIGN_IN_URL);
        });
    }

    /**
     * Verifies {@code PASSWORD_RESET} renders its subject, greets the recipient by first name and links to the reset
     * URL in both bodies.
     */
    @Test
    void rendersPasswordReset() {
        Map<String, String> params = Map.of(PARAM_FIRST_NAME, FIRST_NAME, PARAM_RESET_URL, RESET_URL);

        runner.run(context -> {
            RenderedEmail renderedEmail = context.getBean(EmailRenderer.class)
                    .render(EmailTemplate.PASSWORD_RESET, params);

            assertThat(renderedEmail.subject()).isEqualTo(SUBJECT_PASSWORD_RESET);
            assertThat(renderedEmail.html()).contains(FIRST_NAME).contains(String.format(HREF_FORMAT, RESET_URL));
            assertThat(renderedEmail.text()).contains(FIRST_NAME, RESET_URL);
        });
    }

    /**
     * Verifies {@code INVITE} renders its subject, names the inviter and the business, and links to the invite URL in
     * both bodies.
     */
    @Test
    void rendersInvite() {
        Map<String, String> params = Map.of(PARAM_INVITER_NAME, INVITER_NAME, PARAM_BUSINESS_NAME, BUSINESS_NAME,
                PARAM_INVITE_URL, INVITE_URL);

        runner.run(context -> {
            RenderedEmail renderedEmail = context.getBean(EmailRenderer.class).render(EmailTemplate.INVITE, params);

            assertThat(renderedEmail.subject()).isEqualTo(SUBJECT_INVITE);
            assertThat(renderedEmail.html()).contains(INVITER_NAME, BUSINESS_NAME)
                    .contains(String.format(HREF_FORMAT, INVITE_URL));
            assertThat(renderedEmail.text()).contains(INVITER_NAME, BUSINESS_NAME, INVITE_URL);
        });
    }

    /**
     * Verifies a parameter holding markup is escaped in the HTML body, so a caller can never inject HTML, and kept as
     * written in the plain-text body, which is never read as HTML.
     */
    @Test
    void escapesValuesInHtmlOnly() {
        Map<String, String> params = Map.of(PARAM_FIRST_NAME, HTML_FIRST_NAME, PARAM_VERIFICATION_URL,
                VERIFICATION_URL);

        runner.run(context -> {
            RenderedEmail renderedEmail = context.getBean(EmailRenderer.class).render(TEMPLATE, params);

            assertThat(renderedEmail.html()).contains(ESCAPED_FIRST_NAME).doesNotContain(HTML_FIRST_NAME);
            assertThat(renderedEmail.text()).contains(HTML_FIRST_NAME);
        });
    }

    /**
     * Verifies {@code RenderedEmail.toString} shows the subject only, never a body, which may hold a secret link.
     */
    @Test
    void renderedEmailToStringShowsSubjectOnly() {
        runner.run(context -> {
            RenderedEmail renderedEmail = context.getBean(EmailRenderer.class).render(TEMPLATE, PARAMS);

            assertThat(renderedEmail).hasToString(SUBJECT_EMAIL_VERIFICATION);
        });
    }

    /**
     * Verifies {@code render} rejects a {@code null} template or parameter map through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        runner.run(context -> {
            EmailRenderer emailRenderer = context.getBean(EmailRenderer.class);

            assertThatThrownBy(() -> emailRenderer.render(null, PARAMS))
                    .isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> emailRenderer.render(TEMPLATE, null))
                    .isInstanceOf(ConstraintViolationException.class);
        });
    }
}
