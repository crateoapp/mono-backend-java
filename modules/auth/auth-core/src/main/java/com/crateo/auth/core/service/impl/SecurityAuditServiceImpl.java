package com.crateo.auth.core.service.impl;

import com.crateo.auth.core.config.AuthProperties;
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
 * The {@code SecurityAuditService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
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
    public void audit(AuditEntry entry) {
        try {
            securityAuditEventRepo.save(new SecurityAuditEvent(Ids.newId(), entry, clock.instant(), ipRetention));
            log.debug("Audited {} {} for user {}", entry.action(), entry.outcome(), entry.userId());
        } catch (RuntimeException e) {
            log.error("Could not audit {} {} for user {}", entry.action(), entry.outcome(), entry.userId(), e);
        }
    }
}
