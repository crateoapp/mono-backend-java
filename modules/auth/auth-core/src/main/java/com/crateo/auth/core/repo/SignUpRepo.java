package com.crateo.auth.core.repo;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.SignUp;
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
 * Reads and writes {@code SignUp} rows in {@code crateo_auth}. Statuses are passed as the stored {@code SignUpStatus}
 * name. The cleanup delete ages a {@code COMPLETED} row by {@code next_attempt_at}, which no update touches once the
 * row is complete and which is at most one lease after the last run, so it runs along
 * {@code ix_sign_up_status_next_attempt} without a second index.
 */
public interface SignUpRepo extends JpaRepository<SignUp, UUID> {

    @Query("""
            SELECT
                s.id
            FROM
                SignUp s
            WHERE
                s.status IN :open
                AND s.nextAttemptAt <= :now
            ORDER BY
                s.nextAttemptAt
        """)
    List<UUID> findDueIds(@Param("open") Collection<String> open, @Param("now") Instant now, Limit limit);

    @Query("""
            SELECT
                CASE WHEN COUNT(s) > 0 THEN TRUE ELSE FALSE END
            FROM
                SignUp s
            WHERE
                s.userId = :userId
                AND s.status IN :open
        """)
    boolean existsOpenByUserId(@Param("userId") UUID userId, @Param("open") Collection<String> open);

    @AuthTransactional
    @Modifying
    @Query("""
            UPDATE
                SignUp s
            SET
                s.attempts = s.attempts + 1,
                s.nextAttemptAt = :leaseUntil,
                s.updatedAt = :now
            WHERE
                s.id = :id
                AND s.status IN :open
                AND s.nextAttemptAt <= :now
        """)
    int claim(
            @Param("id") UUID id,
            @Param("now") Instant now,
            @Param("leaseUntil") Instant leaseUntil,
            @Param("open") Collection<String> open
    );

    @AuthTransactional
    @Modifying
    @Query("""
            UPDATE
                SignUp s
            SET
                s.status = :to,
                s.updatedAt = :now
            WHERE
                s.id = :id
                AND s.status = :from
                AND s.attempts = :attempt
        """)
    int advance(
            @Param("id") UUID id,
            @Param("to") String to,
            @Param("now") Instant now,
            @Param("from") String from,
            @Param("attempt") int attempt
    );

    @AuthTransactional
    @Modifying
    @Query("""
            UPDATE
                SignUp s
            SET
                s.nextAttemptAt = :nextAttemptAt,
                s.updatedAt = :now
            WHERE
                s.id = :id
                AND s.status IN :open
                AND s.attempts = :attempt
        """)
    int markRetry(
            @Param("id") UUID id,
            @Param("now") Instant now,
            @Param("attempt") int attempt,
            @Param("open") Collection<String> open,
            @Param("nextAttemptAt") Instant nextAttemptAt
    );

    @AuthTransactional
    @Modifying
    @Query("""
            UPDATE
                SignUp s
            SET
                s.status = :failed,
                s.updatedAt = :now
            WHERE
                s.id = :id
                AND s.status IN :open
                AND s.attempts = :attempt
        """)
    int markFailed(
            @Param("id") UUID id,
            @Param("now") Instant now,
            @Param("failed") String failed,
            @Param("attempt") int attempt,
            @Param("open") Collection<String> open
    );

    @AuthTransactional
    @Modifying
    @Query(nativeQuery = true, value = """
            DELETE FROM
                sign_up
            WHERE
                status = :completed
                AND next_attempt_at < :cutoff
            ORDER BY
                next_attempt_at
            LIMIT :limit
        """)
    int deleteCompletedBefore(
            @Param("limit") int limit,
            @Param("cutoff") Instant cutoff,
            @Param("completed") String completed
    );
}
