package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.constant.AuditConstants.FIELD_CLOCK;
import static com.crateo.auth.core.constant.AuditConstants.FIELD_ENTRY;
import static com.crateo.auth.core.constant.AuditConstants.FIELD_PROPERTIES;
import static com.crateo.auth.core.constant.AuditConstants.FIELD_REPOSITORY;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.SecurityAuditEvent;
import com.crateo.auth.core.model.AuditEntry;
import com.crateo.auth.core.repo.SecurityAuditEventRepo;
import com.crateo.auth.core.service.SecurityAuditService;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.id.Ids;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Records security events in {@code security_audit_event} (design doc §8: sign-ins, failures, lockouts). Callers run
 * it in {@code TenantContext.runAsSystem}, since most events happen before any tenant is known.
 *
 * <p>The constraints, {@code @Validated} and the method documentation live on {@code SecurityAuditService}. The
 * {@code Guards} checks remain for direct calls that bypass the proxy.
 */
@Service
public class SecurityAuditServiceImpl implements SecurityAuditService {

    private static final Logger log = LoggerFactory.getLogger(SecurityAuditServiceImpl.class);

    private final SecurityAuditEventRepo repository;
    private final Clock clock;
    private final Duration ipRetention;

    /**
     * Creates the log.
     *
     * @param repository the audit rows
     * @param clock      the clock that stamps each event
     * @param properties the auth settings, for how long client IPs are kept
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public SecurityAuditServiceImpl(@NotNull SecurityAuditEventRepo repository, @NotNull Clock clock,
                                    @NotNull AuthProperties properties) {
        Guards.requireNonNull(repository, FIELD_REPOSITORY);
        Guards.requireNonNull(clock, FIELD_CLOCK);
        Guards.requireNonNull(properties, FIELD_PROPERTIES);
        this.repository = repository;
        this.clock = clock;
        this.ipRetention = properties.cleanup().auditIpRetention();
    }

    @Override
    @AuthTransactional
    public void record(AuditEntry entry) {
        Guards.requireNonNull(entry, FIELD_ENTRY);
        repository.save(new SecurityAuditEvent(Ids.newId(), entry, clock.instant(), ipRetention));
        log.debug("Audited {} {} for user {}", entry.action(), entry.outcome(), entry.userId());
    }
}
