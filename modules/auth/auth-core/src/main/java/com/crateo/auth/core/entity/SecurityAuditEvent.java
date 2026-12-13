package com.crateo.auth.core.entity;

import static com.crateo.auth.core.constant.security.AuditConstants.COLUMN_ACTION;
import static com.crateo.auth.core.constant.security.AuditConstants.COLUMN_CLIENT_IP;
import static com.crateo.auth.core.constant.security.AuditConstants.COLUMN_CLIENT_IP_PURGE_AT;
import static com.crateo.auth.core.constant.security.AuditConstants.COLUMN_OUTCOME;
import static com.crateo.auth.core.constant.security.AuditConstants.FIELD_ENTRY;
import static com.crateo.auth.core.constant.security.AuditConstants.FIELD_IP_RETENTION;
import static com.crateo.auth.core.constant.security.AuditConstants.MAX_CLIENT_IP_LENGTH;
import static com.crateo.auth.core.constant.security.AuditConstants.TABLE_SECURITY_AUDIT_EVENT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_USER_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.ENUM_COLUMN_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;

import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * One row of the security audit log, mapped to {@code security_audit_event}. Not tenant-filtered: many events have no
 * business (a failed sign-in), and the log is read only by AuthModule. Action and outcome are stored as their enum
 * names. Rows are never updated except to clear the client IP once it is due.
 */
@Entity
@Table(name = TABLE_SECURITY_AUDIT_EVENT)
public class SecurityAuditEvent extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @Column(name = COLUMN_BUSINESS_ID, updatable = false)
    private @Nullable UUID businessId;

    @Column(name = COLUMN_USER_ID, updatable = false)
    private @Nullable UUID userId;

    @Column(name = COLUMN_ACTION, nullable = false, updatable = false, length = ENUM_COLUMN_LENGTH)
    private String action;

    @Column(name = COLUMN_OUTCOME, nullable = false, updatable = false, length = ENUM_COLUMN_LENGTH)
    private String outcome;

    @Column(name = COLUMN_CLIENT_IP, length = MAX_CLIENT_IP_LENGTH)
    private @Nullable String clientIp;

    @Column(name = COLUMN_CLIENT_IP_PURGE_AT)
    private @Nullable Instant clientIpPurgeAt;

    @Column(name = COLUMN_CREATED_AT, nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * Required by JPA.
     */
    protected SecurityAuditEvent() {
    }

    @Override
    public @NonNull UUID getId() {
        return id;
    }

    /**
     * Creates the row for {@code entry}. A client IP longer than {@code MAX_CLIENT_IP_LENGTH} is cut to fit, and is
     * due to be cleared {@code ipRetention} after {@code now}.
     *
     * @param id          the primary key (UUIDv7)
     * @param entry       what happened
     * @param now         when it happened
     * @param ipRetention how long the client IP is kept
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public SecurityAuditEvent(@NotNull UUID id, @NotNull AuditEntry entry, @NotNull Instant now,
                              @NotNull Duration ipRetention) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(entry, FIELD_ENTRY);
        Guards.requireNonNull(now, FIELD_NOW);
        Guards.requireNonNull(ipRetention, FIELD_IP_RETENTION);
        this.id = id;
        this.businessId = entry.businessId();
        this.userId = entry.userId();
        this.action = entry.action().name();
        this.outcome = entry.outcome().name();
        this.clientIp = StringUtils.truncate(entry.clientIp(), MAX_CLIENT_IP_LENGTH);
        this.clientIpPurgeAt = Objects.isNull(clientIp) ? null : now.plus(ipRetention);
        this.createdAt = now;
    }

    /**
     * Returns what was attempted.
     *
     * @return the {@code action} as an {@code AuditAction}
     */
    public AuditAction getAction() {
        return AuditAction.valueOf(action);
    }

    /**
     * Returns how it ended.
     *
     * @return the {@code outcome} as an {@code AuditOutcome}
     */
    public AuditOutcome getOutcome() {
        return AuditOutcome.valueOf(outcome);
    }

    /**
     * Returns the business the event concerns.
     *
     * @return the {@code businessId}, or {@code null} when no business is known
     */
    public @Nullable UUID getBusinessId() {
        return businessId;
    }

    /**
     * Returns the user the event concerns.
     *
     * @return the {@code userId}, or {@code null} when no user is known
     */
    public @Nullable UUID getUserId() {
        return userId;
    }

    /**
     * Returns the caller's IP address, personal data kept only until {@code clientIpPurgeAt}.
     *
     * @return the {@code clientIp}, or {@code null} when unknown or already cleared
     */
    public @Nullable String getClientIp() {
        return clientIp;
    }

    /**
     * Returns when the cleanup job clears the client IP.
     *
     * @return the {@code clientIpPurgeAt}, or {@code null} once cleared or when there was no IP
     */
    public @Nullable Instant getClientIpPurgeAt() {
        return clientIpPurgeAt;
    }

    /**
     * Returns when the event happened.
     *
     * @return the {@code createdAt}
     */
    public Instant getCreatedAt() {
        return createdAt;
    }
}
