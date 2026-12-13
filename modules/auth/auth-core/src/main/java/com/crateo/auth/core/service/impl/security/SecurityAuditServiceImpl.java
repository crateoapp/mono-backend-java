package com.crateo.auth.core.service.impl.security;

import static com.crateo.auth.core.constant.AuthConstants.AUTH_TRANSACTION_MANAGER;
import static com.crateo.auth.core.constant.security.AuditConstants.AUTH_AUDIT_EXECUTOR;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.entity.SecurityAuditEvent;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.repo.SecurityAuditEventRepo;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.tenant.TenantContext;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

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
    private final TaskExecutor auditExecutor;
    private final TransactionTemplate newTransaction;

    /**
     * Creates the log.
     *
     * @param clock                  the clock that stamps each event
     * @param properties             the auth settings, for how long client IPs are kept
     * @param securityAuditEventRepo the audit rows
     * @param auditExecutor          the pool that writes async and after-commit entries
     * @param transactionManager     the auth transaction manager, for each write's own transaction
     */
    public SecurityAuditServiceImpl(
            Clock clock,
            AuthProperties properties,
            SecurityAuditEventRepo securityAuditEventRepo,
            @Qualifier(AUTH_AUDIT_EXECUTOR) TaskExecutor auditExecutor,
            @Qualifier(AUTH_TRANSACTION_MANAGER) PlatformTransactionManager transactionManager
    ) {
        this.securityAuditEventRepo = securityAuditEventRepo;
        this.clock = clock;
        this.ipRetention = properties.cleanup().auditIpRetention();
        this.auditExecutor = auditExecutor;
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public void audit(AuditEntry entry) {
        Instant now = clock.instant();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            submitAfterCommit(entry, now);
        } else if (entry.async()) {
            submit(entry, now);
        } else {
            write(entry, now);
        }
    }

    /**
     * Submits {@code entry} when the caller's transaction commits, and drops it on rollback.
     *
     * @param entry what happened
     * @param now   when it happened
     */
    private void submitAfterCommit(AuditEntry entry, Instant now) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {

            @Override
            public void afterCommit() {
                submit(entry, now);
            }

            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    log.debug("Dropped audit {} {} for user {}: the transaction did not commit", entry.action(),
                            entry.outcome(), entry.userId());
                }
            }
        });
    }

    /**
     * Hands {@code entry} to the audit pool.
     *
     * @param entry what happened
     * @param now   when it happened
     */
    private void submit(AuditEntry entry, Instant now) {
        auditExecutor.execute(() -> write(entry, now));
    }

    /**
     * Saves {@code entry} in a new transaction in the system scope, logging any failure.
     *
     * @param entry what happened
     * @param now   when it happened
     */
    private void write(AuditEntry entry, Instant now) {
        try {
            TenantContext.runAsSystem(() -> newTransaction.executeWithoutResult(status ->
                    securityAuditEventRepo.save(new SecurityAuditEvent(Ids.newId(), entry, now, ipRetention))));
            log.debug("Audited {} {} for user {}", entry.action(), entry.outcome(), entry.userId());
        } catch (RuntimeException e) {
            log.error("Could not audit {} {} for user {}", entry.action(), entry.outcome(), entry.userId(), e);
        }
    }
}
