package com.crateo.auth.core.repo;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.entity.SecurityAuditEvent;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.service.impl.security.SecurityAuditServiceImpl;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.core.task.SyncTaskExecutor;

/**
 * Runs {@code SecurityAuditEventRepo} against the real auth schema: saving an event, the bounded, oldest-first
 * clearing of client IPs that are due, and audits inside a committed or rolled-back transaction.
 */
@Tag(INTEGRATION)
class SecurityAuditEventRepoIntegrationTest {

    private static final Duration IP_RETENTION = Duration.ofDays(90);
    private static final Duration STEP = Duration.ofMinutes(1);
    private static final int CLEANUP_LIMIT = 2;
    private static final String ACTION_FAILED = "The audited action failed";

    private final ModuleDatabase moduleDatabase = AuthDatabase.get();
    private final SecurityAuditEventRepo securityAuditEventRepo =
            moduleDatabase.repository(SecurityAuditEventRepo.class);

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();

    /**
     * Empties the auth tables, so each test starts from a known state.
     */
    @BeforeEach
    void emptyTable() {
        moduleDatabase.deleteAll();
    }

    /**
     * A saved event reads back with every column as written, its IP due for clearing after the retention.
     */
    @Test
    void savedEventReadsBack() {
        UUID id = save(NOW, CLIENT_IP);

        SecurityAuditEvent found = load(id);

        assertThat(found.getId()).isEqualTo(id);
        assertThat(found.getAction()).isEqualTo(AuditAction.SIGN_IN);
        assertThat(found.getOutcome()).isEqualTo(AuditOutcome.SUCCESS);
        assertThat(found.getUserId()).isEqualTo(userId);
        assertThat(found.getBusinessId()).isEqualTo(businessId);
        assertThat(found.getClientIp()).isEqualTo(CLIENT_IP);
        assertThat(found.getClientIpPurgeAt()).isEqualTo(NOW.plus(IP_RETENTION));
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
    }

    /**
     * {@code SecurityAuditService.audit} inside a transaction that commits writes nothing before the commit, and
     * exactly one event after it.
     */
    @Test
    void auditInCommittedTransactionIsWrittenAfterCommit() {
        SecurityAuditService securityAuditService = securityAuditService();

        long beforeCommit = moduleDatabase.inTransaction(() -> {
            securityAuditService.audit(auditEntry());
            return securityAuditEventRepo.count();
        });

        assertThat(beforeCommit).isZero();
        assertThat(eventCount()).isOne();
    }

    /**
     * {@code SecurityAuditService.audit} inside a transaction that rolls back leaves no event: the action it described
     * never took place.
     */
    @Test
    void auditInRolledBackTransactionIsDropped() {
        SecurityAuditService securityAuditService = securityAuditService();

        assertThatIllegalStateException().isThrownBy(() -> moduleDatabase.inTransaction(() -> {
            securityAuditService.audit(auditEntry());
            throw new IllegalStateException(ACTION_FAILED);
        }));

        assertThat(eventCount()).isZero();
    }

    /**
     * {@code clearExpiredClientIps} clears at most {@code limit} IPs whose purge time has passed, oldest first, and
     * leaves the rest of each row alone.
     */
    @Test
    void clearExpiredClientIpsClearsOldestDueUpToLimit() {
        UUID oldest = save(NOW.minus(STEP.multipliedBy(3)), CLIENT_IP);
        UUID older = save(NOW.minus(STEP.multipliedBy(2)), CLIENT_IP);
        UUID dueLast = save(NOW.minus(STEP), CLIENT_IP);
        UUID notDue = save(NOW, CLIENT_IP);
        Instant purgeTime = NOW.plus(IP_RETENTION);

        int cleared = moduleDatabase.inTransaction(
                () -> securityAuditEventRepo.clearExpiredClientIps(purgeTime, CLEANUP_LIMIT));

        assertThat(cleared).isEqualTo(CLEANUP_LIMIT);
        assertIpCleared(oldest);
        assertIpCleared(older);
        assertThat(load(dueLast).getClientIp()).isEqualTo(CLIENT_IP);
        assertThat(load(notDue).getClientIp()).isEqualTo(CLIENT_IP);
    }

    /**
     * An event recorded without a client IP has nothing to clear and no purge time.
     */
    @Test
    void eventWithoutIpIsNeverDue() {
        UUID id = save(NOW.minus(IP_RETENTION), null);

        int cleared = moduleDatabase.inTransaction(
                () -> securityAuditEventRepo.clearExpiredClientIps(NOW.plus(IP_RETENTION), CLEANUP_LIMIT));

        assertThat(cleared).isZero();
        assertThat(load(id).getClientIpPurgeAt()).isNull();
    }

    /**
     * Builds the audit service over the real auth schema, writing on the caller's thread.
     *
     * @return the service
     */
    private SecurityAuditService securityAuditService() {
        AuthProperties properties = mock(AuthProperties.class, Answers.RETURNS_DEEP_STUBS);
        when(properties.cleanup().auditIpRetention()).thenReturn(IP_RETENTION);
        return new SecurityAuditServiceImpl(CLOCK, properties, securityAuditEventRepo, new SyncTaskExecutor(),
                moduleDatabase.transactionManager());
    }

    /**
     * Returns a successful sign-up by the test user.
     *
     * @return the entry
     */
    private AuditEntry auditEntry() {
        return new AuditEntry(AuditAction.SIGN_UP, AuditOutcome.SUCCESS, userId, businessId, CLIENT_IP);
    }

    /**
     * Counts the saved events.
     *
     * @return the count
     */
    private long eventCount() {
        return moduleDatabase.inTransaction(securityAuditEventRepo::count);
    }

    /**
     * Saves a successful sign-in by the test user, recorded at {@code at} from {@code clientIp}.
     *
     * @param at       when it happened
     * @param clientIp the client IP, or {@code null}
     * @return the event's id
     */
    private UUID save(Instant at, String clientIp) {
        UUID id = Ids.newId();
        AuditEntry entry = new AuditEntry(AuditAction.SIGN_IN, AuditOutcome.SUCCESS, userId, businessId, clientIp);
        moduleDatabase.persist(new SecurityAuditEvent(id, entry, at, IP_RETENTION));
        return id;
    }

    /**
     * Loads the event {@code id}.
     *
     * @param id the event
     * @return the event
     */
    private SecurityAuditEvent load(UUID id) {
        return moduleDatabase.inTransaction(() -> securityAuditEventRepo.findById(id).orElseThrow());
    }

    /**
     * Asserts that event {@code id} lost its client IP and purge time, and kept its action.
     *
     * @param id the event
     */
    private void assertIpCleared(UUID id) {
        SecurityAuditEvent event = load(id);
        assertThat(event.getClientIp()).isNull();
        assertThat(event.getClientIpPurgeAt()).isNull();
        assertThat(event.getAction()).isEqualTo(AuditAction.SIGN_IN);
    }
}
