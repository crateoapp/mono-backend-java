package com.crateo.notification.core.entity;

import static com.crateo.notification.api.NotificationApiConstants.FIELD_PARAMS;
import static com.crateo.notification.api.NotificationApiConstants.FIELD_RECIPIENT;
import static com.crateo.notification.api.NotificationApiConstants.FIELD_TEMPLATE;
import static com.crateo.notification.core.constant.EmailConstants.COLUMN_LAST_ERROR;
import static com.crateo.notification.core.constant.EmailConstants.COLUMN_PARAMS;
import static com.crateo.notification.core.constant.EmailConstants.COLUMN_RECIPIENT;
import static com.crateo.notification.core.constant.EmailConstants.COLUMN_SENT_AT;
import static com.crateo.notification.core.constant.EmailConstants.COLUMN_TEMPLATE;
import static com.crateo.notification.core.constant.EmailConstants.JSON_COLUMN_DEFINITION;
import static com.crateo.notification.core.constant.EmailConstants.MAX_LAST_ERROR_LENGTH;
import static com.crateo.notification.core.constant.EmailConstants.TABLE_EMAIL_DELIVERY;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ATTEMPTS;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_NEXT_ATTEMPT_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_STATUS;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_UPDATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.ENUM_COLUMN_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;

import com.crateo.notification.api.enums.EmailTemplate;
import com.crateo.notification.core.enums.EmailDeliveryStatus;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * One email to send, mapped to {@code email_delivery}: a system table, since an email belongs to a user rather than a
 * business. The template and status are stored as their enum names, {@code params} as a JSON object.
 *
 * <p>Created {@code PENDING}; every later change is a conditional update in {@code EmailDeliveryRepo} that checks the
 * status and attempt number it expects, so the row needs no {@code @Version}. {@code params} may hold a secret (a
 * verification link), so it is cleared once the email is {@code SENT} or {@code FAILED}.
 */
@Entity
@Table(name = TABLE_EMAIL_DELIVERY)
public class EmailDelivery extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @Column(name = COLUMN_TEMPLATE, nullable = false, updatable = false, length = ENUM_COLUMN_LENGTH)
    private String template;

    @Column(name = COLUMN_RECIPIENT, nullable = false, updatable = false, length = MAX_EMAIL_LENGTH)
    private String recipient;

    @Column(name = COLUMN_PARAMS, columnDefinition = JSON_COLUMN_DEFINITION)
    private @Nullable String params;

    @Column(name = COLUMN_STATUS, nullable = false, length = ENUM_COLUMN_LENGTH)
    private String status;

    @Column(name = COLUMN_ATTEMPTS, nullable = false)
    private int attempts;

    @Column(name = COLUMN_NEXT_ATTEMPT_AT, nullable = false)
    private Instant nextAttemptAt;

    @Column(name = COLUMN_LAST_ERROR, length = MAX_LAST_ERROR_LENGTH)
    private @Nullable String lastError;

    @Column(name = COLUMN_SENT_AT)
    private @Nullable Instant sentAt;

    @Column(name = COLUMN_CREATED_AT, nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = COLUMN_UPDATED_AT, nullable = false)
    private Instant updatedAt;

    /**
     * Required by JPA.
     */
    protected EmailDelivery() {
    }

    /**
     * Creates a {@code PENDING} delivery, due at once, with no attempts yet. {@code params} is required here; the
     * field is nullable only because sending or failing clears it.
     *
     * @param id        the primary key (UUIDv7)
     * @param now       the creation time, also when the first attempt is due
     * @param params    the template's parameters as a JSON object
     * @param template  which email to send
     * @param recipient the address to send it to, already validated by {@code SendEmailCommand}
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null, {@code params} or
     *                                                             {@code recipient} is blank, or {@code recipient}
     *                                                             is longer than {@code MAX_EMAIL_LENGTH}
     */
    public EmailDelivery(
            @NotNull UUID id,
            @NotNull Instant now,
            @SuppressWarnings("NullableProblems") @NotBlank String params,
            @NotNull EmailTemplate template,
            @NotBlank @Size(max = MAX_EMAIL_LENGTH) String recipient
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(now, FIELD_NOW);
        Guards.requireNotBlank(params, FIELD_PARAMS);
        Guards.requireNonNull(template, FIELD_TEMPLATE);
        Guards.requireNotBlank(recipient, FIELD_RECIPIENT);
        Guards.requireMaxLength(recipient, MAX_EMAIL_LENGTH, FIELD_RECIPIENT);
        this.id = id;
        this.template = template.name();
        this.recipient = recipient;
        this.params = params;
        this.status = EmailDeliveryStatus.PENDING.name();
        this.attempts = 0;
        this.nextAttemptAt = now;
        this.createdAt = now;
        this.updatedAt = now;
    }

    @Override
    public @NonNull UUID getId() {
        return id;
    }

    /**
     * Returns which email this is.
     *
     * @return the {@code template} as an {@code EmailTemplate}
     */
    public EmailTemplate getTemplate() {
        return EmailTemplate.valueOf(template);
    }

    /**
     * Returns the address the email goes to.
     *
     * @return the {@code recipient}
     */
    public String getRecipient() {
        return recipient;
    }

    /**
     * Returns the template's parameters as a JSON object, until the email is {@code SENT} or {@code FAILED}.
     *
     * @return the {@code params}, or {@code null} once cleared
     */
    public @Nullable String getParams() {
        return params;
    }

    /**
     * Returns where the delivery is.
     *
     * @return the {@code status} as an {@code EmailDeliveryStatus}
     */
    public EmailDeliveryStatus getStatus() {
        return EmailDeliveryStatus.valueOf(status);
    }

    /**
     * Returns how many times a sender has claimed the email, counting the current claim.
     *
     * @return the {@code attempts}
     */
    public int getAttempts() {
        return attempts;
    }

    /**
     * Returns when the email is next due: the next try while {@code PENDING}, the end of the claim while
     * {@code SENDING}.
     *
     * @return the {@code nextAttemptAt}
     */
    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    /**
     * Returns the last failure, its exception class and message, cut to {@code MAX_LAST_ERROR_LENGTH}.
     *
     * @return the {@code lastError}, or {@code null} when no attempt has failed
     */
    public @Nullable String getLastError() {
        return lastError;
    }

    /**
     * Returns when the mail server accepted the email.
     *
     * @return the {@code sentAt}, or {@code null} until {@code SENT}
     */
    public @Nullable Instant getSentAt() {
        return sentAt;
    }

    /**
     * Returns when the email was queued.
     *
     * @return the {@code createdAt}
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns when the delivery last changed.
     *
     * @return the {@code updatedAt}
     */
    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
