package com.crateo.auth.core.component;

import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.AUTH_RESEND_EXECUTOR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.verification.api.VerificationApi;
import com.crateo.verification.api.dto.command.StartEmailVerificationCommand;
import com.crateo.verification.api.dto.command.StartInviteCommand;
import com.crateo.verification.api.dto.command.StartPasswordResetCommand;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.annotation.Async;

/**
 * Unit tests for {@code VerificationEmailSender}, called directly (without the async proxy): the command it sends,
 * a new key per send (the invite's own ID for an invite), which port method each variant calls, the pool it names,
 * and a failure that is logged rather than thrown.
 */
class VerificationEmailSenderTest {

    private static final String UNAVAILABLE = "Verification is unavailable";
    private static final int TWO_SENDS = 2;
    private static final String SEND = "send";
    private static final String SEND_ACCOUNT_EXISTS = "sendAccountExists";
    private static final String SEND_PASSWORD_RESET = "sendPasswordReset";
    private static final String SEND_INVITE = "sendInvite";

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
     * Verifies {@code sendAccountExists} asks VerificationModule for the account-exists variant of the link, under a
     * new key, and never for the plain one.
     */
    @Test
    void sendAccountExistsUsesAccountExistsPort() {
        verificationEmailSender.sendAccountExists(userId, EMAIL, FIRST_NAME);

        ArgumentCaptor<StartEmailVerificationCommand> sent =
                ArgumentCaptor.forClass(StartEmailVerificationCommand.class);
        verify(verificationApi).startAccountExistsVerification(sent.capture());
        assertThat(sent.getValue().userId()).isEqualTo(userId);
        assertThat(sent.getValue().email()).isEqualTo(EMAIL);
        assertThat(sent.getValue().firstName()).isEqualTo(FIRST_NAME);
        verify(verificationApi, never()).startEmailVerification(any());
    }

    /**
     * Verifies {@code sendPasswordReset} asks VerificationModule for a reset link under a new key each time, and never
     * for a verification link.
     */
    @Test
    void sendPasswordResetUsesResetPortUnderNewKey() {
        verificationEmailSender.sendPasswordReset(userId, EMAIL, FIRST_NAME);
        verificationEmailSender.sendPasswordReset(userId, EMAIL, FIRST_NAME);

        ArgumentCaptor<StartPasswordResetCommand> sent = ArgumentCaptor.forClass(StartPasswordResetCommand.class);
        verify(verificationApi, times(TWO_SENDS)).startPasswordReset(sent.capture());
        List<StartPasswordResetCommand> commands = sent.getAllValues();
        assertThat(commands).allSatisfy(command -> {
            assertThat(command.userId()).isEqualTo(userId);
            assertThat(command.email()).isEqualTo(EMAIL);
            assertThat(command.firstName()).isEqualTo(FIRST_NAME);
        });
        assertThat(commands.getFirst().idempotencyKey()).isNotEqualTo(commands.getLast().idempotencyKey());
        verify(verificationApi, never()).startEmailVerification(any());
    }

    /**
     * Verifies {@code sendInvite} asks VerificationModule for an invite link keyed by the invite's ID, so a retry of
     * the same invite repeats the first send instead of revoking it.
     */
    @Test
    void sendInviteKeysByInviteId() {
        UUID inviteId = Ids.newId();

        verificationEmailSender.sendInvite(inviteId, EMAIL, FIRST_NAME, BUSINESS_NAME);

        verify(verificationApi).startInvite(
                new StartInviteCommand(IdempotencyKey.of(inviteId), inviteId, EMAIL, FIRST_NAME, BUSINESS_NAME));
    }

    /**
     * Verifies {@code sendInvite} runs on the resend pool too.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void sendInviteRunsOnResendPool() throws NoSuchMethodException {
        Async async = VerificationEmailSender.class
                .getMethod(SEND_INVITE, UUID.class, String.class, String.class, String.class)
                .getAnnotation(Async.class);

        assertThat(async.value()).isEqualTo(AUTH_RESEND_EXECUTOR);
    }

    /**
     * Verifies every send runs on the resend pool, apart from the sign-up pool.
     *
     * @param method the method's name
     * @throws NoSuchMethodException if the method is renamed
     */
    @ParameterizedTest
    @ValueSource(strings = {SEND, SEND_ACCOUNT_EXISTS, SEND_PASSWORD_RESET})
    void runsOnResendPool(String method) throws NoSuchMethodException {
        Async async = VerificationEmailSender.class.getMethod(method, UUID.class, String.class, String.class)
                .getAnnotation(Async.class);

        assertThat(async.value()).isEqualTo(AUTH_RESEND_EXECUTOR);
    }

    /**
     * Verifies a failure to send any link is not thrown, since nobody waits for the result.
     */
    @Test
    void swallowsFailure() {
        when(verificationApi.startEmailVerification(any())).thenThrow(new IllegalStateException(UNAVAILABLE));
        when(verificationApi.startAccountExistsVerification(any())).thenThrow(new IllegalStateException(UNAVAILABLE));
        when(verificationApi.startPasswordReset(any())).thenThrow(new IllegalStateException(UNAVAILABLE));
        when(verificationApi.startInvite(any())).thenThrow(new IllegalStateException(UNAVAILABLE));

        assertThatCode(() -> verificationEmailSender.sendInvite(Ids.newId(), EMAIL, FIRST_NAME, BUSINESS_NAME))
                .doesNotThrowAnyException();
        assertThatCode(() -> verificationEmailSender.send(userId, EMAIL, FIRST_NAME)).doesNotThrowAnyException();
        assertThatCode(() -> verificationEmailSender.sendAccountExists(userId, EMAIL, FIRST_NAME))
                .doesNotThrowAnyException();
        assertThatCode(() -> verificationEmailSender.sendPasswordReset(userId, EMAIL, FIRST_NAME))
                .doesNotThrowAnyException();
    }
}
