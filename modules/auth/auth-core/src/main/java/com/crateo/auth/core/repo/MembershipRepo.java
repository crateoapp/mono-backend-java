package com.crateo.auth.core.repo;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.Membership;
import com.crateo.auth.core.model.MembershipGrant;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code Membership} rows in {@code crateo_auth}. Statuses and roles are passed as their stored
 * names; {@code changeStatus} bumps {@code version} itself and names the business explicitly. {@code lockByRole} has
 * no transaction of its own: its locks last until its caller's commits.
 */
public interface MembershipRepo extends JpaRepository<Membership, UUID> {

    @AuthTransactional(readOnly = true)
    @Query("""
            SELECT NEW com.crateo.auth.core.model.MembershipGrant
                (m.businessId, r.locationId, r.role)
            FROM
                Membership m
            JOIN
                MembershipRole r ON r.membershipId = m.id
            WHERE
                m.userId = :userId
                AND m.status = :status
        """)
    List<MembershipGrant> findGrants(@Param("userId") UUID userId, @Param("status") String status);

    @AuthTransactional(readOnly = true)
    @Query("""
            SELECT
                m.status
            FROM
                Membership m
            JOIN
                AppUser u ON u.id = m.userId
            WHERE
                m.businessId = :businessId
                AND u.email = :email
        """)
    Optional<String> findStatusByEmail(@Param("email") String email, @Param("businessId") UUID businessId);

    @AuthTransactional(readOnly = true)
    @Query("""
            SELECT
                m.status
            FROM
                Membership m
            WHERE
                m.userId = :userId
                AND m.businessId = :businessId
        """)
    Optional<String> findStatus(@Param("userId") UUID userId, @Param("businessId") UUID businessId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT
                m
            FROM
                Membership m
            JOIN
                MembershipRole r ON r.membershipId = m.id
            WHERE
                m.businessId = :businessId
                AND m.status = :status
                AND r.role = :role
        """)
    List<Membership> lockByRole(
            @Param("role") String role,
            @Param("status") String status,
            @Param("businessId") UUID businessId
    );

    @AuthTransactional
    @Modifying
    @Query("""
            UPDATE
                Membership m
            SET
                m.status = :to,
                m.updatedAt = :now,
                m.version = m.version + 1
            WHERE
                m.userId = :userId
                AND m.businessId = :businessId
                AND m.status = :from
        """)
    int changeStatus(
            @Param("to") String to,
            @Param("now") Instant now,
            @Param("from") String from,
            @Param("userId") UUID userId,
            @Param("businessId") UUID businessId
    );
}
