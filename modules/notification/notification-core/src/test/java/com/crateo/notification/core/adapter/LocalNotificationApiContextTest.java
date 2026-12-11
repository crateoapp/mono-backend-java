package com.crateo.notification.core.adapter;

import static com.crateo.notification.api.NotificationApiConstants.MAX_EMAIL_PARAMS;
import static com.crateo.notification.api.NotificationApiConstants.MAX_EMAIL_PARAM_NAME_LENGTH;
import static com.crateo.notification.api.NotificationApiConstants.MAX_EMAIL_PARAM_VALUE_LENGTH;
import static com.crateo.notification.core.NotificationTestFixtures.CLOCK;
import static com.crateo.notification.core.NotificationTestFixtures.PARAMS;
import static com.crateo.notification.core.NotificationTestFixtures.PROPERTIES;
import static com.crateo.notification.core.NotificationTestFixtures.RECIPIENT;
import static com.crateo.notification.core.NotificationTestFixtures.TEMPLATE;
import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_MODE_PROPERTY;
import static com.crateo.platform.core.CoreConstants.MODE_LOCAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.crateo.notification.api.NotificationApi;
import com.crateo.notification.api.dto.command.SendEmailCommand;
import com.crateo.notification.core.component.EmailRenderer;
import com.crateo.notification.core.repo.EmailDeliveryRepo;
import com.crateo.notification.core.service.EmailDeliveryService;
import com.crateo.notification.core.service.impl.EmailDeliveryServiceImpl;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import jakarta.mail.internet.InternetAddress;
import jakarta.validation.ConstraintViolationException;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mail.javamail.JavaMailSender;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests {@code LocalNotificationApi} and {@code EmailDeliveryServiceImpl} as Spring builds them: the adapter is
 * registered only in {@code local} mode, and both beans check their arguments through method validation, including
 * the limits on {@code SendEmailCommand.params} that only the Jakarta constraints express.
 */
class LocalNotificationApiContextTest {

    private static final String MODE_REMOTE = "remote";
    private static final String PROPERTY_FORMAT = "%s=%s";
    private static final String PARAM_NAME_FORMAT = "param%d";
    private static final String NAME_CHARACTER = "n";
    private static final String VALUE_CHARACTER = "v";
    private static final String EXTRA_VALUE = "value";
    private static final String BLANK_NAME = " ";

    private final EmailDeliveryService emailDeliveryService = mock(EmailDeliveryService.class);
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(LocalNotificationApi.class)
            .withBean(EmailDeliveryService.class, () -> emailDeliveryService);

    /**
     * Verifies the adapter is the {@code NotificationApi} when no mode is set, and is a CGLIB proxy, which
     * {@code @Validated} needs.
     */
    @Test
    void registeredByDefault() {
        runner.run(context -> assertThat(AopUtils.isCglibProxy(context.getBean(NotificationApi.class))).isTrue());
    }

    /**
     * Verifies the adapter is registered in {@code local} mode.
     */
    @Test
    void registeredInLocalMode() {
        runner.withPropertyValues(String.format(PROPERTY_FORMAT, NOTIFICATION_MODE_PROPERTY, MODE_LOCAL))
                .run(context -> assertThat(context).hasSingleBean(NotificationApi.class));
    }

    /**
     * Verifies the adapter stays out of the context in any other mode, where a remote client takes its place.
     */
    @Test
    void absentInOtherModes() {
        runner.withPropertyValues(String.format(PROPERTY_FORMAT, NOTIFICATION_MODE_PROPERTY, MODE_REMOTE))
                .run(context -> assertThat(context).doesNotHaveBean(NotificationApi.class));
    }

    /**
     * Verifies {@code sendEmail} rejects a {@code null} command through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void sendEmailRejectsNullCommand() {
        assertRejected(null);
    }

    /**
     * Verifies {@code sendEmail} accepts exactly {@code MAX_EMAIL_PARAMS} parameters and hands the command on.
     */
    @Test
    void sendEmailAcceptsMaximumParams() {
        SendEmailCommand command = commandWith(paramsOfSize(MAX_EMAIL_PARAMS));

        runner.run(context -> {
            context.getBean(NotificationApi.class).sendEmail(command);

            verify(emailDeliveryService).queue(command);
        });
    }

    /**
     * Verifies {@code sendEmail} rejects more than {@code MAX_EMAIL_PARAMS} parameters, which the command's
     * constructor allows, before the service runs.
     */
    @Test
    void sendEmailRejectsTooManyParams() {
        assertRejected(commandWith(paramsOfSize(MAX_EMAIL_PARAMS + 1)));
    }

    /**
     * Verifies {@code sendEmail} rejects a blank parameter name before the service runs.
     */
    @Test
    void sendEmailRejectsBlankParamName() {
        assertRejected(commandWith(PARAMS, BLANK_NAME, EXTRA_VALUE));
    }

    /**
     * Verifies {@code sendEmail} rejects a parameter name longer than {@code MAX_EMAIL_PARAM_NAME_LENGTH}.
     */
    @Test
    void sendEmailRejectsLongParamName() {
        assertRejected(commandWith(PARAMS, NAME_CHARACTER.repeat(MAX_EMAIL_PARAM_NAME_LENGTH + 1), EXTRA_VALUE));
    }

    /**
     * Verifies {@code sendEmail} rejects a parameter value longer than {@code MAX_EMAIL_PARAM_VALUE_LENGTH}.
     */
    @Test
    void sendEmailRejectsLongParamValue() {
        assertRejected(commandWith(PARAMS, NAME_CHARACTER,
                VALUE_CHARACTER.repeat(MAX_EMAIL_PARAM_VALUE_LENGTH + 1)));
    }

    /**
     * Verifies {@code EmailDeliveryServiceImpl.queue} and {@code deliver} reject {@code null} through method
     * validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void serviceRejectsNullArguments() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(EmailDeliveryServiceImpl.class, () -> new EmailDeliveryServiceImpl(CLOCK,
                        JsonMapper.builder().build(), mock(JavaMailSender.class), mock(EmailRenderer.class),
                        PROPERTIES, mock(EmailDeliveryRepo.class), mock(ApplicationEventPublisher.class),
                        mock(InternetAddress.class), mock(CommandIdempotency.class)))
                .run(context -> {
                    EmailDeliveryService proxiedEmailDeliveryService = context.getBean(EmailDeliveryService.class);

                    assertThatThrownBy(() -> proxiedEmailDeliveryService.queue(null))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedEmailDeliveryService.deliver(null))
                            .isInstanceOf(ConstraintViolationException.class);
                });
    }

    /**
     * Asserts {@code sendEmail(command)} fails method validation and never reaches the service.
     *
     * @param command the invalid command
     */
    private void assertRejected(SendEmailCommand command) {
        runner.run(context -> {
            NotificationApi notificationApi = context.getBean(NotificationApi.class);

            assertThatThrownBy(() -> notificationApi.sendEmail(command))
                    .isInstanceOf(ConstraintViolationException.class);
            verifyNoInteractions(emailDeliveryService);
        });
    }

    /**
     * Builds a command with the valid parameters plus {@code name} set to {@code value}.
     *
     * @param params the valid parameters
     * @param name   the extra parameter's name
     * @param value  its value
     * @return the command
     */
    private static SendEmailCommand commandWith(Map<String, String> params, String name, String value) {
        Map<String, String> all = new HashMap<>(params);
        all.put(name, value);
        return commandWith(all);
    }

    /**
     * Builds a command with {@code params}.
     *
     * @param params the parameters
     * @return the command
     */
    private static SendEmailCommand commandWith(Map<String, String> params) {
        return new SendEmailCommand(IdempotencyKey.of(Ids.newId()), TEMPLATE, RECIPIENT, params);
    }

    /**
     * Builds {@code size} parameters: the valid ones, then numbered extras.
     *
     * @param size how many parameters
     * @return the parameters
     */
    private static Map<String, String> paramsOfSize(int size) {
        Map<String, String> params = new HashMap<>(PARAMS);
        IntStream.range(params.size(), size).forEach(index ->
                params.put(String.format(PARAM_NAME_FORMAT, index), EXTRA_VALUE));
        return params;
    }
}
