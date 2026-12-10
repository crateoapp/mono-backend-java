package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.entity.SecurityAuditEvent;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.model.AuditEntry;
import com.crateo.auth.core.repo.SecurityAuditEventRepo;
import com.crateo.platform.contracts.id.Ids;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;

/**
 * Unit tests for {@code SecurityAuditServiceImpl}: an entry is saved with a new id, the clock's time and the configured
 * IP retention.
 */
class SecurityAuditServiceImplTest {

    private static final Duration IP_RETENTION = Duration.ofDays(90);

    /**
     * Verifies {@code audit} saves one event carrying the entry, stamped now, with its IP due after the retention.
     */
    @Test
    void auditSavesEvent() {
        SecurityAuditEventRepo securityAuditEventRepo = mock(SecurityAuditEventRepo.class);
        AuthProperties properties = mock(AuthProperties.class, Answers.RETURNS_DEEP_STUBS);
        when(properties.cleanup().auditIpRetention()).thenReturn(IP_RETENTION);
        UUID userId = Ids.newId();
        UUID businessId = Ids.newId();
        AuditEntry entry = new AuditEntry(AuditAction.SIGN_OUT, AuditOutcome.SUCCESS, userId, businessId, CLIENT_IP);

        new SecurityAuditServiceImpl(securityAuditEventRepo, CLOCK, properties).audit(entry);

        ArgumentCaptor<SecurityAuditEvent> saved = ArgumentCaptor.forClass(SecurityAuditEvent.class);
        verify(securityAuditEventRepo).save(saved.capture());
        SecurityAuditEvent event = saved.getValue();
        assertThat(event.getId()).isNotNull();
        assertThat(event.getAction()).isEqualTo(AuditAction.SIGN_OUT);
        assertThat(event.getOutcome()).isEqualTo(AuditOutcome.SUCCESS);
        assertThat(event.getUserId()).isEqualTo(userId);
        assertThat(event.getBusinessId()).isEqualTo(businessId);
        assertThat(event.getClientIp()).isEqualTo(CLIENT_IP);
        assertThat(event.getCreatedAt()).isEqualTo(NOW);
        assertThat(event.getClientIpPurgeAt()).isEqualTo(NOW.plus(IP_RETENTION));
    }
}
