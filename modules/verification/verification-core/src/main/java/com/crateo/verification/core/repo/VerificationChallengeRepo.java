package com.crateo.verification.core.repo;

import com.crateo.verification.core.config.VerificationTransactional;
import com.crateo.verification.core.entity.VerificationChallenge;
import com.crateo.verification.core.model.OpenChallenge;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code VerificationChallenge} rows in {@code crateo_verification}.
 */
public interface VerificationChallengeRepo extends JpaRepository<VerificationChallenge, UUID> {

    @Query("""
            SELECT NEW com.crateo.verification.core.model.OpenChallenge
                (c.id, c.subjectId, c.expiresAt)
            FROM
                VerificationChallenge c
            WHERE
                c.tokenHash = :tokenHash
                AND c.purpose = :purpose
                AND c.consumedAt IS NULL
                AND c.revokedAt IS NULL
                AND c.expiresAt > :now
        """)
    Optional<OpenChallenge> findOpen(
            @Param("now") Instant now,
            @Param("purpose") String purpose,
            @Param("tokenHash") byte[] tokenHash
    );

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE
                VerificationChallenge c
            SET
                c.revokedAt = :now
            WHERE
                c.subjectId = :subjectId
                AND c.purpose = :purpose
                AND c.consumedAt IS NULL
                AND c.revokedAt IS NULL
        """)
    int revokeOpen(@Param("now") Instant now, @Param("subjectId") UUID subjectId, @Param("purpose") String purpose);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE
                VerificationChallenge c
            SET
                c.consumedAt = :now
            WHERE
                c.id = :id
                AND c.consumedAt IS NULL
                AND c.revokedAt IS NULL
                AND c.expiresAt > :now
        """)
    int consume(@Param("now") Instant now, @Param("id") UUID id);

    @VerificationTransactional
    @Modifying
    @Query(nativeQuery = true, value = """
            DELETE FROM
                verification_challenge
            WHERE
                expires_at < :cutoff
            ORDER BY
                expires_at
            LIMIT :limit
        """)
    int deleteExpired(@Param("cutoff") Instant cutoff, @Param("limit") int limit);
}
