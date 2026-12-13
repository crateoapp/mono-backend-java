package com.crateo.auth.core.model.security;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code AuditEntry}'s 5-argument constructor, which keeps existing callers synchronous.
 */
class AuditEntryTest {

    /**
     * Verifies the 5-argument constructor keeps every part and sets {@code async} to {@code false}.
     */
    @Test
    void fiveArgumentEntryIsSync() {
        UUID userId = Ids.newId();
        UUID businessId = Ids.newId();

        AuditEntry entry = new AuditEntry(AuditAction.SIGN_UP, AuditOutcome.SUCCESS, userId, businessId, CLIENT_IP);

        assertThat(entry)
                .isEqualTo(new AuditEntry(AuditAction.SIGN_UP, AuditOutcome.SUCCESS, userId, businessId, CLIENT_IP,
                        false));
    }
}
