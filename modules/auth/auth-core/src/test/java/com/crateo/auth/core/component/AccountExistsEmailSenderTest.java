package com.crateo.auth.core.component;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.SIGN_IN_URL;
import static com.crateo.auth.core.AuthTestFixtures.SIGN_IN_URL_SETTING;
import static com.crateo.auth.core.AuthTestFixtures.boundProperties;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.AUTH_RESEND_EXECUTOR;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_FIRST_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_SIGN_IN_URL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.notification.api.NotificationApi;
import com.crateo.notification.api.dto.command.SendEmailCommand;
import com.crateo.notification.api.enums.EmailTemplate;
import com.crateo.platform.contracts.id.Ids;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.annotation.Async;

/**
 * Unit tests for {@code AccountExistsEmailSender}, called directly (without the async proxy): the email it queues,
 * a new key per send, the pool it names, and a failure that is logged rather than thrown.
 */
class AccountExistsEmailSenderTest {

    private static final String UNAVAILABLE = "Notification is unavailable";
    private static final String SEND = "send";
    private static final int TWO_SENDS = 2;

    private final NotificationApi notificationApi = mock(NotificationApi.class);
    private final AccountExistsEmailSender accountExistsEmailSender = new AccountExistsEmailSender(
            boundProperties(Map.of(SIGN_IN_URL_SETTING, SIGN_IN_URL)), notificationApi);

    private final UUID userId = Ids.newId();

    /**
     * Verifies each send queues the {@code ACCOUNT_EXISTS} email to the address, greeting the user by name and
     * linking to the configured sign-in page, under a new idempotency key.
     */
    @Test
    void queuesAccountExistsEmailUnderNewKey() {
        accountExistsEmailSender.send(userId, EMAIL, FIRST_NAME);
        accountExistsEmailSender.send(userId, EMAIL, FIRST_NAME);

        ArgumentCaptor<SendEmailCommand> sent = ArgumentCaptor.forClass(SendEmailCommand.class);
        verify(notificationApi, times(TWO_SENDS)).sendEmail(sent.capture());
        List<SendEmailCommand> commands = sent.getAllValues();
        assertThat(commands).allSatisfy(command -> {
            assertThat(command.template()).isEqualTo(EmailTemplate.ACCOUNT_EXISTS);
            assertThat(command.recipient()).isEqualTo(EMAIL);
            assertThat(command.params()).isEqualTo(Map.of(PARAM_FIRST_NAME, FIRST_NAME, PARAM_SIGN_IN_URL,
                    SIGN_IN_URL));
        });
        assertThat(commands.getFirst().idempotencyKey()).isNotEqualTo(commands.getLast().idempotencyKey());
    }

    /**
     * Verifies {@code send} runs on the resend pool, apart from the sign-up pool.
     *
     * @throws NoSuchMethodException if {@code send} is renamed
     */
    @Test
    void runsOnResendPool() throws NoSuchMethodException {
        Async async = AccountExistsEmailSender.class.getMethod(SEND, UUID.class, String.class, String.class)
                .getAnnotation(Async.class);

        assertThat(async.value()).isEqualTo(AUTH_RESEND_EXECUTOR);
    }

    /**
     * Verifies a failure to queue the email is not thrown, since nobody waits for the result.
     */
    @Test
    void swallowsFailure() {
        when(notificationApi.sendEmail(any())).thenThrow(new IllegalStateException(UNAVAILABLE));

        assertThatCode(() -> accountExistsEmailSender.send(userId, EMAIL, FIRST_NAME)).doesNotThrowAnyException();
    }
}
