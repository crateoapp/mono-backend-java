package com.crateo.auth.core.repo;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.RefreshToken;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code RefreshToken} rows in {@code crateo_auth}. {@code revokeAllOfUser} signs a user out in every
 * business at once, so its caller runs it in the system scope, where the tenant filter is off; it uses the index the
 * {@code user_id} foreign key has.
 */
public interface RefreshTokenRepo extends JpaRepository<RefreshToken, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findByTokenHash(byte[] tokenHash);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE
                RefreshToken t
            SET
                t.revokedAt = :now
            WHERE
                t.familyId = :familyId
                AND t.revokedAt IS NULL
        """)
    int revokeFamily(@Param("familyId") UUID familyId, @Param("now") Instant now);

    @Modifying
    @Query("""
            UPDATE
                RefreshToken t
            SET
                t.revokedAt = :now
            WHERE
                t.userId = :userId
                AND t.revokedAt IS NULL
        """)
    int revokeAllOfUser(@Param("userId") UUID userId, @Param("now") Instant now);

    @AuthTransactional
    @Modifying
    @Query(nativeQuery = true, value = """
            DELETE FROM
                refresh_token
            WHERE
                expires_at < :cutoff
            ORDER BY
                expires_at
            LIMIT :limit
        """)
    int deleteExpired(@Param("cutoff") Instant cutoff, @Param("limit") int limit);
}
