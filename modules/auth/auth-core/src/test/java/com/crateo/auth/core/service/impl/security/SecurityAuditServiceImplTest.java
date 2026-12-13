package com.crateo.auth.core.service.impl.security;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.entity.SecurityAuditEvent;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.repo.SecurityAuditEventRepo;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.tenant.TenantContext;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Unit tests for {@code SecurityAuditServiceImpl}: the sync, async and in-transaction paths, the event saved in its own
 * transaction and the system scope, and a failed save logged, not thrown.
 */
class SecurityAuditServiceImplTest {

    private static final Duration IP_RETENTION = Duration.ofDays(90);
    private static final Instant LATER = NOW.plus(Duration.ofMinutes(1));
    private static final String DATABASE_DOWN = "Database is down";

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final AuditEntry syncEntry =
            new AuditEntry(AuditAction.SIGN_UP, AuditOutcome.SUCCESS, userId, businessId, CLIENT_IP);
    private final AuditEntry asyncEntry =
            new AuditEntry(AuditAction.SIGN_IN, AuditOutcome.SUCCESS, userId, businessId, CLIENT_IP, true);
    private final List<Runnable> queued = new ArrayList<>();
    private final TaskExecutor auditExecutor = queued::add;
    private final Clock clock = mock(Clock.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final SecurityAuditEventRepo securityAuditEventRepo = mock(SecurityAuditEventRepo.class);
    private final SecurityAuditServiceImpl securityAuditService = new SecurityAuditServiceImpl(clock, properties(),
            securityAuditEventRepo, auditExecutor, transactionManager);

    /**
     * Stamps events {@code NOW} at the call and {@code LATER} on any later read, and hands each write a transaction.
     */
    SecurityAuditServiceImplTest() {
        when(clock.instant()).thenReturn(NOW, LATER);
        TransactionStatus transactionStatus = mock(TransactionStatus.class);
        when(transactionManager.getTransaction(any())).thenReturn(transactionStatus);
    }

    /**
     * Ends the transaction synchronization a test started, so it never leaks into the next test.
     */
    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    /**
     * Verifies a sync entry outside a transaction is saved before {@code audit} returns, in a new transaction and the
     * system scope, carrying the entry, stamped now, with its IP due after the retention.
     */
    @Test
    void savesSyncEntryAtOnce() {
        when(securityAuditEventRepo.save(any())).thenAnswer(call -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return call.getArgument(0);
        });

        securityAuditService.audit(syncEntry);

        SecurityAuditEvent event = savedEvent();
        assertThat(event.getId()).isNotNull();
        assertThat(event.getAction()).isEqualTo(AuditAction.SIGN_UP);
        assertThat(event.getOutcome()).isEqualTo(AuditOutcome.SUCCESS);
        assertThat(event.getUserId()).isEqualTo(userId);
        assertThat(event.getBusinessId()).isEqualTo(businessId);
        assertThat(event.getClientIp()).isEqualTo(CLIENT_IP);
        assertThat(event.getCreatedAt()).isEqualTo(NOW);
        assertThat(event.getClientIpPurgeAt()).isEqualTo(NOW.plus(IP_RETENTION));
        assertThat(queued).isEmpty();
        assertNewTransaction();
    }

    /**
     * Verifies an async entry outside a transaction is only queued on the pool, and saved when the pool runs it,
     * stamped with the time of the call.
     */
    @Test
    void queuesAsyncEntry() {
        securityAuditService.audit(asyncEntry);

        verify(securityAuditEventRepo, never()).save(any());
        assertThat(queued).hasSize(1);

        queued.getFirst().run();

        assertThat(savedEvent().getCreatedAt()).isEqualTo(NOW);
        assertNewTransaction();
    }

    /**
     * Verifies an entry recorded inside a transaction, even a sync one, waits for the commit and is then queued.
     */
    @Test
    void queuesEntryAfterCommit() {
        TransactionSynchronizationManager.initSynchronization();

        securityAuditService.audit(syncEntry);

        verify(securityAuditEventRepo, never()).save(any());
        assertThat(queued).isEmpty();

        TransactionSynchronization synchronization = TransactionSynchronizationManager.getSynchronizations().getFirst();
        synchronization.afterCommit();
        synchronization.afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
        queued.getFirst().run();

        assertThat(savedEvent().getCreatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies an entry recorded inside a transaction that rolls back is never queued or saved.
     */
    @Test
    void dropsEntryOnRollback() {
        TransactionSynchronizationManager.initSynchronization();

        securityAuditService.audit(asyncEntry);
        TransactionSynchronizationManager.getSynchronizations().getFirst()
                .afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);

        assertThat(queued).isEmpty();
        verify(securityAuditEventRepo, never()).save(any());
    }

    /**
     * Verifies a failed save never reaches the caller, so it can't fail the request it describes.
     */
    @Test
    void failedSaveIsNotThrown() {
        when(securityAuditEventRepo.save(any())).thenThrow(new DataAccessResourceFailureException(DATABASE_DOWN));

        assertThatCode(() -> securityAuditService.audit(syncEntry)).doesNotThrowAnyException();
        verify(securityAuditEventRepo).save(any());
    }

    /**
     * Returns the one event saved.
     *
     * @return the event
     */
    private SecurityAuditEvent savedEvent() {
        ArgumentCaptor<SecurityAuditEvent> saved = ArgumentCaptor.forClass(SecurityAuditEvent.class);
        verify(securityAuditEventRepo).save(saved.capture());
        return saved.getValue();
    }

    /**
     * Asserts the save ran in a new transaction of its own, which committed.
     */
    private void assertNewTransaction() {
        ArgumentCaptor<TransactionDefinition> definition = ArgumentCaptor.forClass(TransactionDefinition.class);
        verify(transactionManager).getTransaction(definition.capture());
        assertThat(definition.getValue().getPropagationBehavior())
                .isEqualTo(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        verify(transactionManager).commit(any());
    }

    /**
     * Returns auth settings with only the audit IP retention, the one setting the service reads.
     *
     * @return the settings
     */
    private static AuthProperties properties() {
        AuthProperties properties = mock(AuthProperties.class, Answers.RETURNS_DEEP_STUBS);
        when(properties.cleanup().auditIpRetention()).thenReturn(IP_RETENTION);
        return properties;
    }
}
