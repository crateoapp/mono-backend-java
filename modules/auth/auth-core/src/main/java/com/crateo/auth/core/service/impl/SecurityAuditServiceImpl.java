package com.crateo.auth.core.service.impl;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.SecurityAuditEvent;
import com.crateo.auth.core.model.AuditEntry;
import com.crateo.auth.core.repo.SecurityAuditEventRepo;
import com.crateo.auth.core.service.SecurityAuditService;
import com.crateo.platform.contracts.id.Ids;
import java.time.Clock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Records security events in {@code security_audit_event} (design doc §8: sign-ins, failures, lockouts). Callers run
 * it in {@code TenantContext.runAsSystem}, since most events happen before any tenant is known.
 *
 * <p>The constraints, {@code @Validated} and the method documentation live on {@code SecurityAuditService}.
 */
@Service
public class SecurityAuditServiceImpl implements SecurityAuditService {

    private static final Logger log = LoggerFactory.getLogger(SecurityAuditServiceImpl.class);

    private final SecurityAuditEventRepo securityAuditEventRepo;
    private final Clock clock;
    private final Duration ipRetention;

    /**
     * Creates the log.
     *
     * @param securityAuditEventRepo the audit rows
     * @param clock                  the clock that stamps each event
     * @param properties             the auth settings, for how long client IPs are kept
     */
    public SecurityAuditServiceImpl(SecurityAuditEventRepo securityAuditEventRepo, Clock clock,
                                    AuthProperties properties) {
        this.securityAuditEventRepo = securityAuditEventRepo;
        this.clock = clock;
        this.ipRetention = properties.cleanup().auditIpRetention();
    }

    @Override
    @AuthTransactional
    public void record(AuditEntry entry) {
        securityAuditEventRepo.save(new SecurityAuditEvent(Ids.newId(), entry, clock.instant(), ipRetention));
        log.debug("Audited {} {} for user {}", entry.action(), entry.outcome(), entry.userId());
    }
}
