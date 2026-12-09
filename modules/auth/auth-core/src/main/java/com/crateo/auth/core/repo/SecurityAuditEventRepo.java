package com.crateo.auth.core.repo;

import static com.crateo.auth.core.constant.AuditConstants.PARAM_LIMIT;
import static com.crateo.auth.core.constant.AuditConstants.PARAM_NOW;
import static com.crateo.auth.core.constant.AuditConstants.SQL_CLEAR_EXPIRED_CLIENT_IPS;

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

    /**
     * Clears the client IP of up to {@code limit} rows whose IP was due before {@code now}, oldest first, in its own
     * short transaction. The {@code ix_security_audit_ip_purge} range scan skips rows already cleared.
     *
     * @param now   the current time
     * @param limit the most rows to change
     * @return the number of rows changed
     */
    @AuthTransactional
    @Modifying
    @Query(value = SQL_CLEAR_EXPIRED_CLIENT_IPS, nativeQuery = true)
    int clearExpiredClientIps(@Param(PARAM_NOW) Instant now, @Param(PARAM_LIMIT) int limit);
}
