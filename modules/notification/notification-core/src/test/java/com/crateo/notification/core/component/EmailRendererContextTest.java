package com.crateo.notification.core.component;

import static com.crateo.notification.api.NotificationApiConstants.PARAM_FIRST_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_VERIFICATION_URL;
import static com.crateo.notification.core.NotificationTestFixtures.FIRST_NAME;
import static com.crateo.notification.core.NotificationTestFixtures.PARAMS;
import static com.crateo.notification.core.NotificationTestFixtures.TEMPLATE;
import static com.crateo.notification.core.NotificationTestFixtures.VERIFICATION_URL;
import static com.crateo.notification.core.constant.EmailConstants.SUBJECT_EMAIL_VERIFICATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
