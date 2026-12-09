package com.crateo.auth.core.repo;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.SecurityAuditEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Writes {@code SecurityAuditEvent} rows in {@code crateo_auth}, and clears client IPs once they are due.
 */
public interface SecurityAuditEventRepo extends JpaRepository<SecurityAuditEvent, UUID> {

    @AuthTransactional
    @Modifying
    @Query(nativeQuery = true, value = """
            UPDATE
                security_audit_event
            SET
                client_ip = NULL,
                client_ip_purge_at = NULL
            WHERE
                client_ip_purge_at < :now
            ORDER BY
                client_ip_purge_at
            LIMIT :limit
        """)
    int clearExpiredClientIps(@Param("now") Instant now, @Param("limit") int limit);
}
