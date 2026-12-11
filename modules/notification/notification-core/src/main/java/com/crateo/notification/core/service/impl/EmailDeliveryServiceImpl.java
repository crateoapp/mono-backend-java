package com.crateo.notification.core.service.impl;

import static com.crateo.notification.core.constant.EmailConstants.DUE_STATUSES;
import static com.crateo.notification.core.constant.EmailConstants.FIRST_ATTEMPT;
import static com.crateo.notification.core.constant.EmailConstants.LAST_ERROR_FORMAT;
import static com.crateo.notification.core.constant.EmailConstants.MAX_LAST_ERROR_LENGTH;
import static com.crateo.notification.core.constant.EmailConstants.MSG_PARAMS_MISSING;
import static com.crateo.notification.core.constant.EmailConstants.NOTIFICATION_EMAIL_FROM;
import static com.crateo.notification.core.constant.EmailConstants.OPERATION_SEND_EMAIL;
import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_COMMAND_IDEMPOTENCY;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;

import com.crateo.notification.api.dto.command.SendEmailCommand;
import com.crateo.notification.api.dto.result.SendEmailResult;
import com.crateo.notification.core.component.EmailRenderer;
import com.crateo.notification.core.config.NotificationProperties;
import com.crateo.notification.core.config.NotificationTransactional;
import com.crateo.notification.core.entity.EmailDelivery;
import com.crateo.notification.core.enums.EmailDeliveryStatus;
import com.crateo.notification.core.model.EmailQueuedEvent;
import com.crateo.notification.core.model.RenderedEmail;
import com.crateo.notification.core.repo.EmailDeliveryRepo;
import com.crateo.notification.core.service.EmailDeliveryService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * The {@code EmailDeliveryService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class EmailDeliveryServiceImpl implements EmailDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(EmailDeliveryServiceImpl.class);
    private static final TypeReference<Map<String, String>> PARAMS_TYPE = new TypeReference<>() {};

    private final Clock clock;
    private final JsonMapper jsonMapper;
    private final InternetAddress from;
    private final JavaMailSender mailSender;
    private final EmailRenderer emailRenderer;
    private final EmailDeliveryRepo emailDeliveryRepo;
    private final NotificationProperties.Email settings;
    private final ApplicationEventPublisher eventPublisher;
    private final CommandIdempotency commandIdempotency;

    /**
     * Creates the service.
     *
     * @param clock              the clock that stamps each delivery and decides what is due
     * @param jsonMapper         writes and reads each delivery's parameters
     * @param mailSender         hands emails to the mail server
     * @param emailRenderer      renders each email's subject and bodies
     * @param properties         the notification settings, for the lease and the retry delays
     * @param emailDeliveryRepo  the delivery rows
     * @param eventPublisher     publishes {@code EmailQueuedEvent} inside the queuing transaction
     * @param from               the sender of every email
     * @param commandIdempotency the notification module's command idempotency
     */
    public EmailDeliveryServiceImpl(
            Clock clock,
            JsonMapper jsonMapper,
            JavaMailSender mailSender,
            EmailRenderer emailRenderer,
            NotificationProperties properties,
            EmailDeliveryRepo emailDeliveryRepo,
            ApplicationEventPublisher eventPublisher,
            @Qualifier(NOTIFICATION_EMAIL_FROM) InternetAddress from,
            @Qualifier(NOTIFICATION_COMMAND_IDEMPOTENCY) CommandIdempotency commandIdempotency
    ) {
        this.clock = clock;
        this.jsonMapper = jsonMapper;
        this.from = from;
        this.mailSender = mailSender;
        this.emailRenderer = emailRenderer;
        this.emailDeliveryRepo = emailDeliveryRepo;
        this.settings = properties.email();
        this.eventPublisher = eventPublisher;
        this.commandIdempotency = commandIdempotency;
    }

    @Override
    @NotificationTransactional
    public SendEmailResult queue(SendEmailCommand command) {
        return commandIdempotency.call(OPERATION_SEND_EMAIL, command.idempotencyKey(), command,
                SendEmailResult.class, () -> {
                    UUID deliveryId = Ids.newId();
                    emailDeliveryRepo.save(new EmailDelivery(deliveryId, clock.instant(),
                            jsonMapper.writeValueAsString(command.params()), command.template(), command.recipient()));
                    eventPublisher.publishEvent(new EmailQueuedEvent(deliveryId));
                    log.info("Queued email {} ({})", deliveryId, command.template());
                    return new SendEmailResult(deliveryId);
                });
    }

    @Override
    public void deliver(UUID deliveryId) {
        Instant now = clock.instant();
        int claimed = emailDeliveryRepo.claim(deliveryId, now, EmailDeliveryStatus.SENDING.name(),
                now.plus(settings.lease()), DUE_STATUSES);
        if (claimed == NO_ROWS_CHANGED) {
            log.debug("Email {} is not due: already handled, or claimed by another sender", deliveryId);
            return;
        }
        emailDeliveryRepo.findById(deliveryId).ifPresentOrElse(this::send,
                () -> log.warn("Email {} disappeared after it was claimed", deliveryId));
    }

    /**
     * Sends {@code emailDelivery}, which this sender has just claimed, then records the outcome: {@code SENT} when the
     * mail server accepted it; a retry or {@code FAILED} after a temporary failure ({@code MailSendException},
     * {@code MailAuthenticationException}); {@code FAILED} after any other, which a retry could not fix. Recording
     * {@code SENT} stays outside the {@code try}: if it fails the email has still gone, and the claim's lease runs out
     * and the email is sent again, which beats losing it.
     *
     * @param emailDelivery the claimed delivery
     */
    private void send(EmailDelivery emailDelivery) {
        int attempt = emailDelivery.getAttempts();
        try {
            mailSender.send(toMimeMessage(emailDelivery));
        } catch (MailSendException | MailAuthenticationException e) {
            retryOrFail(emailDelivery, attempt, e);
            return;
        } catch (MessagingException | RuntimeException e) {
            fail(emailDelivery, attempt, e);
            return;
        }
        Instant now = clock.instant();
        recorded(emailDelivery, attempt, emailDeliveryRepo.markSent(emailDelivery.getId(), now,
                EmailDeliveryStatus.SENT.name(), attempt, EmailDeliveryStatus.SENDING.name()));
        log.info("Sent email {} ({}) on attempt {}", emailDelivery.getId(), emailDelivery.getTemplate(), attempt);
    }

    /**
     * Renders {@code emailDelivery} from its stored parameters into a UTF-8 message with a plain-text and an HTML
     * body, from {@code from} to its recipient.
     *
     * @param emailDelivery the delivery
     * @return the message, ready to send
     * @throws MessagingException    when the message cannot be built, e.g. a malformed address
     * @throws IllegalStateException when the parameters have been cleared
     */
    private MimeMessage toMimeMessage(EmailDelivery emailDelivery) throws MessagingException {
        String params = Optional.ofNullable(emailDelivery.getParams()).orElseThrow(() ->
                new IllegalStateException(String.format(MSG_PARAMS_MISSING, emailDelivery.getId())));
        RenderedEmail renderedEmail = emailRenderer.render(emailDelivery.getTemplate(),
                jsonMapper.readValue(params, PARAMS_TYPE));
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                StandardCharsets.UTF_8.name());
        helper.setFrom(from);
        helper.setTo(emailDelivery.getRecipient());
        helper.setSubject(renderedEmail.subject());
        helper.setText(renderedEmail.text(), renderedEmail.html());
        return message;
    }

    /**
     * Schedules another attempt of {@code emailDelivery} after a temporary failure, after the wait
     * {@code retryDelays} gives this attempt; on the last attempt, marks it {@code FAILED} instead.
     *
     * @param emailDelivery the claimed delivery
     * @param attempt       the attempt that failed, counted from {@code FIRST_ATTEMPT}
     * @param e             the failure
     */
    private void retryOrFail(EmailDelivery emailDelivery, int attempt, Exception e) {
        if (attempt >= settings.maxAttempts()) {
            fail(emailDelivery, attempt, e);
            return;
        }
        Instant now = clock.instant();
        Instant nextAttemptAt = now.plus(settings.retryDelays().get(attempt - FIRST_ATTEMPT));
        if (recorded(emailDelivery, attempt, emailDeliveryRepo.markRetry(emailDelivery.getId(), now, attempt,
                EmailDeliveryStatus.PENDING.name(), EmailDeliveryStatus.SENDING.name(), lastError(e), nextAttemptAt))) {
            log.warn("Email {} ({}) attempt {} failed with {}; retrying at {}", emailDelivery.getId(),
                    emailDelivery.getTemplate(), attempt, e.getClass().getSimpleName(), nextAttemptAt);
        }
    }

    /**
     * Marks {@code emailDelivery} {@code FAILED} for good and clears its parameters. Logs the exception's class only,
     * since its message may hold the recipient's address; the message is kept in {@code last_error}.
     *
     * @param emailDelivery the claimed delivery
     * @param attempt       the attempt that failed
     * @param e             the failure
     */
    private void fail(EmailDelivery emailDelivery, int attempt, Exception e) {
        if (recorded(emailDelivery, attempt, emailDeliveryRepo.markFailed(emailDelivery.getId(), clock.instant(),
                EmailDeliveryStatus.FAILED.name(), attempt, EmailDeliveryStatus.SENDING.name(), lastError(e)))) {
            log.error("Email {} ({}) failed for good on attempt {} with {}", emailDelivery.getId(),
                    emailDelivery.getTemplate(), attempt, e.getClass().getSimpleName());
        }
    }

    /**
     * Returns whether recording an attempt's outcome changed a row. When it changed none, logs that the claim's lease
     * ran out and another sender claimed the email again, so that sender's outcome stands and the caller skips
     * logging its own. {@code send} ignores the result: the email went out either way.
     *
     * @param emailDelivery the delivery
     * @param attempt       the attempt whose outcome was being recorded
     * @param changed       the rows the update changed
     * @return {@code true} when the outcome was recorded
     */
    private boolean recorded(EmailDelivery emailDelivery, int attempt, int changed) {
        if (changed == NO_ROWS_CHANGED) {
            log.warn("Email {} ({}) lost its claim before attempt {} was recorded", emailDelivery.getId(),
                    emailDelivery.getTemplate(), attempt);
            return false;
        }
        return true;
    }

    /**
     * Returns what {@code last_error} keeps of {@code e}: its class name and message, cut to
     * {@code MAX_LAST_ERROR_LENGTH} so the update never exceeds the column.
     *
     * @param e the failure
     * @return the error text
     */
    private static String lastError(Exception e) {
        return StringUtils.truncate(String.format(LAST_ERROR_FORMAT, e.getClass().getName(), e.getMessage()),
                MAX_LAST_ERROR_LENGTH);
    }
}
