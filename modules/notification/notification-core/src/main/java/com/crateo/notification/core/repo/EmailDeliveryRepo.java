package com.crateo.notification.core.repo;

import com.crateo.notification.core.config.NotificationTransactional;
import com.crateo.notification.core.entity.EmailDelivery;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code EmailDelivery} rows in {@code crateo_notification}.
 */
public interface EmailDeliveryRepo extends JpaRepository<EmailDelivery, UUID> {

    @Query("""
            SELECT
                d.id
            FROM
                EmailDelivery d
            WHERE
                d.status IN :due
                AND d.nextAttemptAt <= :now
            ORDER BY
                d.nextAttemptAt
        """)
    List<UUID> findDueIds(@Param("due") Collection<String> due, @Param("now") Instant now, Limit limit);

    @NotificationTransactional
    @Modifying
    @Query("""
            UPDATE
                EmailDelivery d
            SET
                d.status = :sending,
                d.attempts = d.attempts + 1,
                d.nextAttemptAt = :leaseUntil,
                d.updatedAt = :now
            WHERE
                d.id = :id
                AND d.status IN :due
                AND d.nextAttemptAt <= :now
        """)
    int claim(
            @Param("id") UUID id,
            @Param("now") Instant now,
            @Param("sending") String sending,
            @Param("leaseUntil") Instant leaseUntil,
            @Param("due") Collection<String> due
    );

    @NotificationTransactional
    @Modifying
    @Query("""
            UPDATE
                EmailDelivery d
            SET
                d.status = :sent,
                d.params = NULL,
                d.lastError = NULL,
                d.sentAt = :now,
                d.updatedAt = :now
            WHERE
                d.id = :id
                AND d.status = :sending
                AND d.attempts = :attempt
        """)
    int markSent(
            @Param("id") UUID id,
            @Param("now") Instant now,
            @Param("sent") String sent,
            @Param("attempt") int attempt,
            @Param("sending") String sending
    );

    @NotificationTransactional
    @Modifying
    @Query("""
            UPDATE
                EmailDelivery d
            SET
                d.status = :pending,
                d.nextAttemptAt = :nextAttemptAt,
                d.lastError = :lastError,
                d.updatedAt = :now
            WHERE
                d.id = :id
                AND d.status = :sending
                AND d.attempts = :attempt
        """)
    int markRetry(
            @Param("id") UUID id,
            @Param("now") Instant now,
            @Param("attempt") int attempt,
            @Param("pending") String pending,
            @Param("sending") String sending,
            @Param("lastError") String lastError,
            @Param("nextAttemptAt") Instant nextAttemptAt
    );

    @NotificationTransactional
    @Modifying
    @Query("""
            UPDATE
                EmailDelivery d
            SET
                d.status = :failed,
                d.params = NULL,
                d.lastError = :lastError,
                d.updatedAt = :now
            WHERE
                d.id = :id
                AND d.status = :sending
                AND d.attempts = :attempt
        """)
    int markFailed(
            @Param("id") UUID id,
            @Param("now") Instant now,
            @Param("failed") String failed,
            @Param("attempt") int attempt,
            @Param("sending") String sending,
            @Param("lastError") String lastError
    );
}
