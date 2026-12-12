package com.crateo.auth.core.component;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.constant.EmailVerificationConstants.AUTH_RESEND_EXECUTOR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.verification.api.VerificationApi;
import com.crateo.verification.api.dto.command.StartEmailVerificationCommand;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.annotation.Async;

/**
 * Unit tests for {@code VerificationEmailSender}, called directly (without the async proxy): the command it sends,
 * a new key per send, the pool it names, and a failure that is logged rather than thrown.
 */
class VerificationEmailSenderTest {

    private static final String UNAVAILABLE = "Verification is unavailable";
    private static final int TWO_SENDS = 2;
    private static final String SEND = "send";

    private final VerificationApi verificationApi = mock(VerificationApi.class);
    private final VerificationEmailSender verificationEmailSender = new VerificationEmailSender(verificationApi);

    private final UUID userId = Ids.newId();

    /**
     * Verifies each send asks VerificationModule for a link to the user's address, greeting them by name, under a new
     * idempotency key, so a second send revokes the first link instead of repeating it.
     */
    @Test
    void sendsUnderNewKeyEachTime() {
        verificationEmailSender.send(userId, EMAIL, FIRST_NAME);
        verificationEmailSender.send(userId, EMAIL, FIRST_NAME);

        ArgumentCaptor<StartEmailVerificationCommand> sent =
                ArgumentCaptor.forClass(StartEmailVerificationCommand.class);
        verify(verificationApi, times(TWO_SENDS)).startEmailVerification(sent.capture());
        List<StartEmailVerificationCommand> commands = sent.getAllValues();
        assertThat(commands).allSatisfy(command -> {
            assertThat(command.userId()).isEqualTo(userId);
            assertThat(command.email()).isEqualTo(EMAIL);
            assertThat(command.firstName()).isEqualTo(FIRST_NAME);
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
        Async async = VerificationEmailSender.class.getMethod(SEND, UUID.class, String.class, String.class)
                .getAnnotation(Async.class);

        assertThat(async.value()).isEqualTo(AUTH_RESEND_EXECUTOR);
    }

    /**
     * Verifies a failure to send is not thrown, since nobody waits for the result.
     */
    @Test
    void swallowsFailure() {
        when(verificationApi.startEmailVerification(any())).thenThrow(new IllegalStateException(UNAVAILABLE));

        assertThatCode(() -> verificationEmailSender.send(userId, EMAIL, FIRST_NAME)).doesNotThrowAnyException();
    }
}
