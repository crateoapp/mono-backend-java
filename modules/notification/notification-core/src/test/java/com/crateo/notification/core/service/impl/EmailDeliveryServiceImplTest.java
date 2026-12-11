package com.crateo.notification.core.service.impl;

import static com.crateo.notification.core.NotificationTestFixtures.CLOCK;
import static com.crateo.notification.core.NotificationTestFixtures.NOW;
import static com.crateo.notification.core.NotificationTestFixtures.PARAMS;
import static com.crateo.notification.core.NotificationTestFixtures.PROPERTIES;
import static com.crateo.notification.core.NotificationTestFixtures.RECIPIENT;
import static com.crateo.notification.core.NotificationTestFixtures.TEMPLATE;
import static com.crateo.notification.core.NotificationTestFixtures.sendEmailCommand;
import static com.crateo.notification.core.constant.EmailConstants.DUE_STATUSES;
import static com.crateo.notification.core.constant.EmailConstants.FIRST_ATTEMPT;
import static com.crateo.notification.core.constant.EmailConstants.LAST_ERROR_FORMAT;
import static com.crateo.notification.core.constant.EmailConstants.MAX_LAST_ERROR_LENGTH;
import static com.crateo.notification.core.constant.EmailConstants.MSG_PARAMS_MISSING;
import static com.crateo.notification.core.constant.EmailConstants.OPERATION_SEND_EMAIL;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.notification.api.dto.command.SendEmailCommand;
import com.crateo.notification.api.dto.result.SendEmailResult;
import com.crateo.notification.core.component.EmailRenderer;
import com.crateo.notification.core.entity.EmailDelivery;
import com.crateo.notification.core.enums.EmailDeliveryStatus;
import com.crateo.notification.core.model.EmailQueuedEvent;
import com.crateo.notification.core.model.RenderedEmail;
import com.crateo.notification.core.repo.EmailDeliveryRepo;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Unit tests for {@code EmailDeliveryServiceImpl}: queuing stores the delivery and publishes its event once per key;
 * delivering claims the email, sends it and records {@code SENT}, schedules a retry after a temporary failure (or
 * fails it on the last attempt), fails it for good after any other failure, and keeps going when its claim was lost.
 */
class EmailDeliveryServiceImplTest {

    private static final int WORK_ARGUMENT = 4;
    private static final int ONE_ROW = 1;
    private static final int SECOND_ATTEMPT = 2;
    private static final String FROM_ADDRESS = "no-reply@crateo.test";
    private static final String SUBJECT = "Verify your email";
    private static final String HTML = "<p>Hello Ada</p>";
    private static final String TEXT = "Hello Ada in plain text";
    private static final String PARAMS_JSON = "{\"firstName\":\"Ada\",\"verificationUrl\":\"https://x.test/v\"}";
    private static final String FAILURE_MESSAGE = "mail server unavailable";
    private static final String TWO_RECIPIENTS = "ada@example.com, bola@example.com";
    private static final String LONG_MESSAGE_CHARACTER = "x";
    private static final TypeReference<Map<String, String>> PARAMS_TYPE = new TypeReference<>() {
    };

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EmailRenderer emailRenderer = mock(EmailRenderer.class);
    private final EmailDeliveryRepo emailDeliveryRepo = mock(EmailDeliveryRepo.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final CommandIdempotency commandIdempotency = mock(CommandIdempotency.class);
    private final InternetAddress from = newAddress();
    private final Duration lease = PROPERTIES.email().lease();
    private final EmailDeliveryServiceImpl emailDeliveryServiceImpl = new EmailDeliveryServiceImpl(CLOCK, jsonMapper,
            mailSender, emailRenderer, PROPERTIES, emailDeliveryRepo, eventPublisher, from, commandIdempotency);
    private final UUID deliveryId = Ids.newId();

    /**
     * Verifies the first {@code queue} runs under {@code OPERATION_SEND_EMAIL} and the command's key, stores a
     * {@code PENDING} delivery with the parameters as JSON, publishes its {@code EmailQueuedEvent} and returns its ID.
     */
    @Test
    void firstQueueStoresDeliveryAndPublishesEvent() {
        SendEmailCommand command = sendEmailCommand();
        when(commandIdempotency.call(eq(OPERATION_SEND_EMAIL), eq(command.idempotencyKey()), eq(command),
                eq(SendEmailResult.class), any()))
                .thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(WORK_ARGUMENT).get());

        SendEmailResult result = emailDeliveryServiceImpl.queue(command);

        ArgumentCaptor<EmailDelivery> saved = ArgumentCaptor.forClass(EmailDelivery.class);
        verify(emailDeliveryRepo).save(saved.capture());
        EmailDelivery emailDelivery = saved.getValue();
        assertThat(emailDelivery.getId()).isEqualTo(result.deliveryId());
        assertThat(emailDelivery.getTemplate()).isEqualTo(TEMPLATE);
        assertThat(emailDelivery.getRecipient()).isEqualTo(RECIPIENT);
        assertThat(jsonMapper.readValue(emailDelivery.getParams(), PARAMS_TYPE)).isEqualTo(PARAMS);
        assertThat(emailDelivery.getStatus()).isEqualTo(EmailDeliveryStatus.PENDING);
        assertThat(emailDelivery.getNextAttemptAt()).isEqualTo(NOW);
        verify(eventPublisher).publishEvent(new EmailQueuedEvent(result.deliveryId()));
    }

    /**
     * Verifies a repeated {@code queue} returns the stored result without storing or publishing anything.
     */
    @Test
    void repeatQueueReturnsStoredResult() {
        SendEmailCommand command = sendEmailCommand();
        SendEmailResult stored = new SendEmailResult(Ids.newId());
        when(commandIdempotency.call(eq(OPERATION_SEND_EMAIL), eq(command.idempotencyKey()), eq(command),
                eq(SendEmailResult.class), any())).thenReturn(stored);

        SendEmailResult result = emailDeliveryServiceImpl.queue(command);

        assertThat(result).isSameAs(stored);
        verifyNoInteractions(emailDeliveryRepo, eventPublisher);
    }

    /**
     * Verifies an email that cannot be claimed (already handled, or held by another sender) is neither read nor sent.
     */
    @Test
    void unclaimedEmailIsLeftAlone() {
        stubClaim(NO_ROWS_CHANGED);

        emailDeliveryServiceImpl.deliver(deliveryId);

        verify(emailDeliveryRepo, never()).findById(any());
        verifyNoInteractions(mailSender, emailRenderer);
    }

    /**
     * Verifies an email whose row is gone after the claim is not sent.
     */
    @Test
    void vanishedEmailIsNotSent() {
        stubClaim(ONE_ROW);
        when(emailDeliveryRepo.findById(deliveryId)).thenReturn(Optional.empty());

        emailDeliveryServiceImpl.deliver(deliveryId);

        verifyNoInteractions(mailSender, emailRenderer);
    }

    /**
     * Verifies a claimed email is rendered from its stored parameters, sent from {@code from} to its recipient with
     * the rendered subject and both bodies, then recorded {@code SENT} for the claimed attempt.
     *
     * @throws Exception if the sent message cannot be read back
     */
    @Test
    void sendsAndRecordsSent() throws Exception {
        stubClaimed(FIRST_ATTEMPT, PARAMS_JSON);
        when(emailDeliveryRepo.markSent(deliveryId, NOW, EmailDeliveryStatus.SENT.name(), FIRST_ATTEMPT,
                EmailDeliveryStatus.SENDING.name())).thenReturn(ONE_ROW);

        emailDeliveryServiceImpl.deliver(deliveryId);

        MimeMessage message = sentMessage();
        assertThat(message.getSubject()).isEqualTo(SUBJECT);
        assertThat(message.getFrom()).containsExactly(from);
        assertThat(message.getRecipients(Message.RecipientType.TO)).containsExactly(new InternetAddress(RECIPIENT));
        assertThat(contentOf(message)).contains(HTML, TEXT);
        verify(emailRenderer).render(TEMPLATE, jsonMapper.readValue(PARAMS_JSON, PARAMS_TYPE));
        verify(emailDeliveryRepo).markSent(deliveryId, NOW, EmailDeliveryStatus.SENT.name(), FIRST_ATTEMPT,
                EmailDeliveryStatus.SENDING.name());
    }

    /**
     * Verifies a sent email whose claim was lost before {@code SENT} was recorded is not retried or failed: it went
     * out, and the sender that took over records its own outcome.
     */
    @Test
    void sentEmailWithLostClaimIsLeftToTheNewSender() {
        stubClaimed(FIRST_ATTEMPT, PARAMS_JSON);
        when(emailDeliveryRepo.markSent(deliveryId, NOW, EmailDeliveryStatus.SENT.name(), FIRST_ATTEMPT,
                EmailDeliveryStatus.SENDING.name())).thenReturn(NO_ROWS_CHANGED);

        emailDeliveryServiceImpl.deliver(deliveryId);

        verify(mailSender).send(any(MimeMessage.class));
        verifyNoRetryOrFailure();
    }

    /**
     * Verifies a {@code MailSendException} on the first attempt schedules a retry after the first delay, keeping the
     * exception's class and message as the last error.
     */
    @Test
    void temporaryFailureSchedulesRetry() {
        stubClaimed(FIRST_ATTEMPT, PARAMS_JSON);
        MailSendException failure = new MailSendException(FAILURE_MESSAGE);
        doThrow(failure).when(mailSender).send(any(MimeMessage.class));
        stubRetry(FIRST_ATTEMPT, ONE_ROW);

        emailDeliveryServiceImpl.deliver(deliveryId);

        verify(emailDeliveryRepo).markRetry(deliveryId, NOW, FIRST_ATTEMPT, EmailDeliveryStatus.PENDING.name(),
                EmailDeliveryStatus.SENDING.name(), lastError(failure), retryAt(FIRST_ATTEMPT));
        verify(emailDeliveryRepo, never()).markFailed(any(), any(), anyString(), anyInt(), anyString(), anyString());
    }

    /**
     * Verifies a {@code MailAuthenticationException} is temporary too, and a later attempt waits that attempt's delay.
     */
    @Test
    void authenticationFailureRetriesAfterThatAttemptsDelay() {
        stubClaimed(SECOND_ATTEMPT, PARAMS_JSON);
        MailAuthenticationException failure = new MailAuthenticationException(FAILURE_MESSAGE);
        doThrow(failure).when(mailSender).send(any(MimeMessage.class));
        stubRetry(SECOND_ATTEMPT, ONE_ROW);

        emailDeliveryServiceImpl.deliver(deliveryId);

        verify(emailDeliveryRepo).markRetry(deliveryId, NOW, SECOND_ATTEMPT, EmailDeliveryStatus.PENDING.name(),
                EmailDeliveryStatus.SENDING.name(), lastError(failure), retryAt(SECOND_ATTEMPT));
    }

    /**
     * Verifies a retry whose claim was lost before it was recorded leaves the email to the sender that took over.
     */
    @Test
    void retryWithLostClaimIsLeftToTheNewSender() {
        stubClaimed(FIRST_ATTEMPT, PARAMS_JSON);
        doThrow(new MailSendException(FAILURE_MESSAGE)).when(mailSender).send(any(MimeMessage.class));
        stubRetry(FIRST_ATTEMPT, NO_ROWS_CHANGED);

        emailDeliveryServiceImpl.deliver(deliveryId);

        verify(emailDeliveryRepo).markRetry(eq(deliveryId), eq(NOW), eq(FIRST_ATTEMPT), anyString(), anyString(),
                anyString(), any());
        verify(emailDeliveryRepo, never()).markFailed(any(), any(), anyString(), anyInt(), anyString(), anyString());
    }

    /**
     * Verifies a temporary failure on the last attempt marks the email {@code FAILED} instead of retrying.
     */
    @Test
    void temporaryFailureOnLastAttemptFails() {
        int lastAttempt = PROPERTIES.email().maxAttempts();
        stubClaimed(lastAttempt, PARAMS_JSON);
        MailSendException failure = new MailSendException(FAILURE_MESSAGE);
        doThrow(failure).when(mailSender).send(any(MimeMessage.class));
        stubFailed(lastAttempt, lastError(failure), ONE_ROW);

        emailDeliveryServiceImpl.deliver(deliveryId);

        verify(emailDeliveryRepo).markFailed(deliveryId, NOW, EmailDeliveryStatus.FAILED.name(), lastAttempt,
                EmailDeliveryStatus.SENDING.name(), lastError(failure));
        verify(emailDeliveryRepo, never()).markRetry(any(), any(), anyInt(), anyString(), anyString(), anyString(),
                any());
    }

    /**
     * Verifies any other runtime failure, e.g. a template that does not render, fails the email for good at once.
     */
    @Test
    void otherFailureFailsAtOnce() {
        stubClaimed(FIRST_ATTEMPT, PARAMS_JSON);
        IllegalArgumentException failure = new IllegalArgumentException(FAILURE_MESSAGE);
        when(emailRenderer.render(any(), any())).thenThrow(failure);
        stubFailed(FIRST_ATTEMPT, lastError(failure), ONE_ROW);

        emailDeliveryServiceImpl.deliver(deliveryId);

        verify(emailDeliveryRepo).markFailed(deliveryId, NOW, EmailDeliveryStatus.FAILED.name(), FIRST_ATTEMPT,
                EmailDeliveryStatus.SENDING.name(), lastError(failure));
        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    /**
     * Verifies a message that cannot be built, here a recipient holding two addresses, fails the email for good with
     * the {@code AddressException} as its last error.
     */
    @Test
    void messageThatCannotBeBuiltFailsAtOnce() {
        EmailDelivery emailDelivery = stubClaimed(FIRST_ATTEMPT, PARAMS_JSON);
        when(emailDelivery.getRecipient()).thenReturn(TWO_RECIPIENTS);

        emailDeliveryServiceImpl.deliver(deliveryId);

        verify(emailDeliveryRepo).markFailed(eq(deliveryId), eq(NOW), eq(EmailDeliveryStatus.FAILED.name()),
                eq(FIRST_ATTEMPT), eq(EmailDeliveryStatus.SENDING.name()),
                argThat(error -> error.startsWith(AddressException.class.getName())));
        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    /**
     * Verifies an email whose parameters were already cleared fails for good instead of being claimed again and
     * again.
     */
    @Test
    void clearedParamsFailAtOnce() {
        stubClaimed(FIRST_ATTEMPT, null);

        emailDeliveryServiceImpl.deliver(deliveryId);

        verify(emailDeliveryRepo).markFailed(deliveryId, NOW, EmailDeliveryStatus.FAILED.name(), FIRST_ATTEMPT,
                EmailDeliveryStatus.SENDING.name(), lastError(
                        new IllegalStateException(String.format(MSG_PARAMS_MISSING, deliveryId))));
        verifyNoInteractions(emailRenderer);
    }

    /**
     * Verifies a failure whose claim was lost before {@code FAILED} was recorded leaves the email to the sender that
     * took over.
     */
    @Test
    void failureWithLostClaimIsLeftToTheNewSender() {
        stubClaimed(FIRST_ATTEMPT, null);
        when(emailDeliveryRepo.markFailed(any(), any(), anyString(), anyInt(), anyString(), anyString()))
                .thenReturn(NO_ROWS_CHANGED);

        emailDeliveryServiceImpl.deliver(deliveryId);

        verify(emailDeliveryRepo).markFailed(eq(deliveryId), eq(NOW), anyString(), eq(FIRST_ATTEMPT), anyString(),
                anyString());
    }

    /**
     * Verifies an error longer than {@code MAX_LAST_ERROR_LENGTH} is cut to fit {@code last_error}.
     */
    @Test
    void longErrorIsCutToTheColumn() {
        stubClaimed(FIRST_ATTEMPT, PARAMS_JSON);
        String longMessage = LONG_MESSAGE_CHARACTER.repeat(MAX_LAST_ERROR_LENGTH);
        when(emailRenderer.render(any(), any())).thenThrow(new IllegalArgumentException(longMessage));

        emailDeliveryServiceImpl.deliver(deliveryId);

        verify(emailDeliveryRepo).markFailed(eq(deliveryId), eq(NOW), anyString(), eq(FIRST_ATTEMPT), anyString(),
                argThat(error -> error.length() == MAX_LAST_ERROR_LENGTH));
    }

    /**
     * Stubs the claim of {@code deliveryId} at {@code NOW}, with a lease until {@code NOW + lease}, to change
     * {@code rows} rows.
     *
     * @param rows the rows the claim changes
     */
    private void stubClaim(int rows) {
        when(emailDeliveryRepo.claim(deliveryId, NOW, EmailDeliveryStatus.SENDING.name(), NOW.plus(lease),
                DUE_STATUSES)).thenReturn(rows);
    }

    /**
     * Stubs a successful claim of a delivery on {@code attempt} with {@code params}, a renderer that renders it, and
     * a mail sender that builds real messages.
     *
     * @param attempt the attempt the claim made
     * @param params  the stored parameters, or {@code null} once cleared
     * @return the claimed delivery, a mock, so a test can change what it holds
     */
    private EmailDelivery stubClaimed(int attempt, @Nullable String params) {
        EmailDelivery emailDelivery = mock(EmailDelivery.class);
        when(emailDelivery.getId()).thenReturn(deliveryId);
        when(emailDelivery.getTemplate()).thenReturn(TEMPLATE);
        when(emailDelivery.getRecipient()).thenReturn(RECIPIENT);
        when(emailDelivery.getParams()).thenReturn(params);
        when(emailDelivery.getAttempts()).thenReturn(attempt);
        stubClaim(ONE_ROW);
        when(emailDeliveryRepo.findById(deliveryId)).thenReturn(Optional.of(emailDelivery));
        when(emailRenderer.render(eq(TEMPLATE), any())).thenReturn(new RenderedEmail(SUBJECT, HTML, TEXT));
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));
        return emailDelivery;
    }

    /**
     * Stubs recording a retry of {@code attempt} to change {@code rows} rows.
     *
     * @param attempt the failed attempt
     * @param rows    the rows the update changes
     */
    private void stubRetry(int attempt, int rows) {
        when(emailDeliveryRepo.markRetry(eq(deliveryId), eq(NOW), eq(attempt), eq(EmailDeliveryStatus.PENDING.name()),
                eq(EmailDeliveryStatus.SENDING.name()), anyString(), any())).thenReturn(rows);
    }

    /**
     * Stubs recording {@code FAILED} for {@code attempt} with {@code lastError} to change {@code rows} rows.
     *
     * @param attempt   the failed attempt
     * @param lastError the error recorded
     * @param rows      the rows the update changes
     */
    private void stubFailed(int attempt, String lastError, int rows) {
        when(emailDeliveryRepo.markFailed(deliveryId, NOW, EmailDeliveryStatus.FAILED.name(), attempt,
                EmailDeliveryStatus.SENDING.name(), lastError)).thenReturn(rows);
    }

    /**
     * Asserts no retry and no failure was recorded.
     */
    private void verifyNoRetryOrFailure() {
        verify(emailDeliveryRepo, never()).markRetry(any(), any(), anyInt(), anyString(), anyString(), anyString(),
                any());
        verify(emailDeliveryRepo, never()).markFailed(any(), any(), anyString(), anyInt(), anyString(), anyString());
    }

    /**
     * Returns the message handed to the mail sender.
     *
     * @return the sent message
     */
    private MimeMessage sentMessage() {
        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(sent.capture());
        return sent.getValue();
    }

    /**
     * Returns {@code message} as it would go over the wire, bodies included.
     *
     * @param message the message
     * @return its raw text
     * @throws Exception if the message cannot be written
     */
    private static String contentOf(MimeMessage message) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        message.writeTo(out);
        return out.toString(StandardCharsets.UTF_8);
    }

    /**
     * Returns when the retry after {@code attempt} is due: {@code NOW} plus that attempt's delay.
     *
     * @param attempt the failed attempt
     * @return the retry time
     */
    private static Instant retryAt(int attempt) {
        return NOW.plus(PROPERTIES.email().retryDelays().get(attempt - FIRST_ATTEMPT));
    }

    /**
     * Returns the {@code last_error} the service records for {@code e}.
     *
     * @param e the failure
     * @return the class name and message
     */
    private static String lastError(Exception e) {
        return String.format(LAST_ERROR_FORMAT, e.getClass().getName(), e.getMessage());
    }

    /**
     * Builds the sender's address.
     *
     * @return the address
     */
    private static InternetAddress newAddress() {
        try {
            return new InternetAddress(FROM_ADDRESS);
        } catch (AddressException e) {
            throw new IllegalStateException(e);
        }
    }
}
